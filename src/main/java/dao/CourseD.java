package dao;

import util.DBUtil;
import vo.Student;
import vo.Teacher;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 动态课程与原四科成绩分开存储。每项写操作与它的审计记录使用同一事务。 */
public class CourseD {
    public enum Role { ADMIN, TEACHER, STUDENT }
    public record Choice(String id, String name) {}
    public record Section(int id, String term, String course, String teacher, int capacity,
                          int enrolled, boolean open, boolean selected, boolean inOtherClass, Integer grade) {}
    public record Member(String id, String name, Integer grade) {}
    public record Preview(String teacher, int section, OiGrades grades, List<OiGrades.Row> rows) {
        public long pending() { return rows.stream().filter(OiGrades.Row::writable).count(); }
        public long unknown() { return rows.stream().filter(row -> row.student() == null).count(); }
        public boolean ready() { return unknown() == 0 && pending() > 0; }
    }
    public record Page(Role role, List<Choice> courses, List<Choice> teachers, List<Section> sections,
                       Section current, List<Member> roster) {}

    public static final class Problem extends RuntimeException {
        private final int status;

        public Problem(int status, String message) {
            super(message);
            this.status = status;
        }

        public int status() { return status; }
    }

    private record Actor(String id, Role role) {}
    private record LockedSection(int course, String term, String teacher, int capacity, boolean open) {}

    private static Actor actor(Object account) {
        if (account instanceof Student s) return new Actor(s.getId(), Role.STUDENT);
        if (account instanceof Teacher t) {
            if ("teacher".equals(t.getRole())) return new Actor(t.getId(), Role.TEACHER);
            if ("admin".equals(t.getRole())) return new Actor(t.getId(), Role.ADMIN);
        }
        throw new Problem(403, "当前账号无权访问课程");
    }

    // 不信任过期的角色信息，重新核对账号是否存在以及教师的当前身份。
    private static void checkAccount(Connection db, Actor user) throws SQLException {
        String sql = user.role == Role.STUDENT
                ? "SELECT 'student' FROM student WHERE id = ?"
                : "SELECT role FROM teacher WHERE id = ?";
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            ps.setString(1, user.id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || !user.role.name().equalsIgnoreCase(rs.getString(1))) {
                    throw new Problem(403, "账号状态已变化，请重新登录");
                }
            }
        }
    }

    public Page page(Object account, Integer sectionId) throws SQLException {
        Actor user = actor(account);
        boolean admin = user.role == Role.ADMIN;
        if (sectionId != null && user.role != Role.TEACHER) {
            throw new Problem(403, "只有任课教师能查看本班名单");
        }
        try (Connection db = DBUtil.getConnection()) {
            checkAccount(db, user);
            List<Choice> courses = admin ? choices(db, "SELECT id, name FROM course ORDER BY name") : List.of();
            List<Choice> teachers = admin ? choices(db,
                    "SELECT id, name FROM teacher WHERE role = 'teacher' ORDER BY id") : List.of();
            List<Section> sections = sections(db, user);
            Section current = null;
            List<Member> roster = List.of();
            if (user.role == Role.TEACHER) {
                if (sectionId != null) {
                    current = sections.stream().filter(s -> s.id == sectionId).findFirst()
                            .orElseThrow(() -> new Problem(403, "该教学班不属于你"));
                } else if (!sections.isEmpty()) {
                    current = sections.getFirst();
                }
                if (current != null) roster = roster(db, current.id, user.id, false);
            }
            return new Page(user.role, courses, teachers, sections, current, roster);
        }
    }

    private List<Choice> choices(Connection db, String sql) throws SQLException {
        List<Choice> values = new ArrayList<>();
        try (PreparedStatement ps = db.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) values.add(new Choice(rs.getString(1), rs.getString(2)));
        }
        return values;
    }

    private List<Section> sections(Connection db, Actor user) throws SQLException {
        String sql = """
                SELECT s.id, s.term, c.name, COALESCE(NULLIF(TRIM(t.name), ''), t.id) AS teacher_name,
                       s.capacity, s.is_open, mine.section_id AS selected_class, mine.grade,
                       (SELECT COUNT(*) FROM course_enrollment e WHERE e.section_id = s.id) AS enrolled
                FROM course_section s
                JOIN course c ON c.id = s.course_id
                JOIN teacher t ON t.id = s.teacher_id
                LEFT JOIN course_enrollment mine
                    ON mine.student_id = ? AND mine.course_id = s.course_id AND mine.term = s.term
                """ + (user.role == Role.TEACHER ? " WHERE s.teacher_id = ?" : "")
                + " ORDER BY s.term DESC, s.id DESC";
        List<Section> rows = new ArrayList<>();
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            ps.setString(1, user.role == Role.STUDENT ? user.id : null);
            if (user.role == Role.TEACHER) ps.setString(2, user.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    Integer selectedClass = rs.getObject("selected_class", Integer.class);
                    boolean selected = selectedClass != null && selectedClass == id;
                    rows.add(new Section(id, rs.getString("term"), rs.getString("name"), rs.getString("teacher_name"),
                            rs.getInt("capacity"), rs.getInt("enrolled"), rs.getBoolean("is_open"),
                            selected, !selected && selectedClass != null,
                            selected ? rs.getObject("grade", Integer.class) : null));
                }
            }
        }
        return rows;
    }

    private List<Member> roster(Connection db, int section, String teacher, boolean lock) throws SQLException {
        String sql = """
                SELECT e.student_id, st.name, e.grade FROM course_enrollment e
                JOIN student st ON st.id = e.student_id
                JOIN course_section s ON e.section_id = s.id
                WHERE e.section_id = ? AND s.teacher_id = ? ORDER BY e.student_id
                """ + (lock ? " FOR UPDATE" : "");
        List<Member> rows = new ArrayList<>();
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            ps.setInt(1, section);
            ps.setString(2, teacher);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(new Member(rs.getString(1), rs.getString(2), rs.getObject(3, Integer.class)));
            }
        }
        return rows;
    }

    public void createCourse(Object account, String name) throws SQLException {
        String title = Objects.toString(name, "").strip();
        write(account, Role.ADMIN, "新增课程", (db, actor) -> {
            if (title.isBlank() || title.length() > 100) throw new Problem(400, "课程名称应为 1 到 100 个字符");
            try {
                update(db, "INSERT INTO course(name) VALUES(?)", title);
            } catch (SQLIntegrityConstraintViolationException e) {
                throw new Problem(409, "已有同名课程，请直接在下方开班");
            }
            return "课程 " + title;
        });
    }

    public void createSection(Object account, int course, String term, String teacher, int capacity) throws SQLException {
        write(account, Role.ADMIN, "创建教学班", (db, actor) -> {
            if (term == null || !term.matches("[1-9][0-9]{3}-[春夏秋冬]")) {
                throw new Problem(400, "请填写四位年份并选择学期");
            }
            if (capacity < 1 || capacity > 1000) throw new Problem(400, "容量应为 1 到 1000 人");
            String sql = """
                    INSERT INTO course_section(course_id, term, teacher_id, capacity)
                    SELECT c.id, ?, t.id, ? FROM course c CROSS JOIN teacher t
                    WHERE c.id = ? AND t.id = ? AND t.role = 'teacher'
                    """;
            try {
                if (update(db, sql, term, capacity, course, teacher) != 1) {
                    throw new Problem(400, "请选择已有课程和任课教师");
                }
            } catch (SQLIntegrityConstraintViolationException e) {
                throw new Problem(409, "本学期该教师已开设这门课程");
            }
            return "课程 #" + course + " 学期 " + term + " 教师 " + teacher + " 容量 " + capacity;
        });
    }

    public void setOpen(Object account, int section, boolean open) throws SQLException {
        write(account, Role.ADMIN, open ? "开放选课" : "关闭选课", (db, actor) -> {
            if (lockSection(db, section).open == open) throw new Problem(409, "选课状态已更新，请刷新后核对");
            update(db, "UPDATE course_section SET is_open = ? WHERE id = ?", open, section);
            return "教学班 #" + section;
        });
    }

    public void enroll(Object account, int section) throws SQLException {
        write(account, Role.STUDENT, "选课", (db, actor) -> {
            LockedSection locked = lockSection(db, section);
            if (!locked.open) throw new Problem(409, "选课已关闭");
            // 先锁教学班再读取已提交的实际人数。学生删除触发级联时无需同步冗余计数。
            try (PreparedStatement ps = db.prepareStatement(
                    "SELECT COUNT(*) FROM course_enrollment WHERE section_id = ?")) {
                ps.setInt(1, section);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) >= locked.capacity) throw new Problem(409, "该班名额已满");
                }
            }
            try {
                update(db, "INSERT INTO course_enrollment(section_id, course_id, term, student_id) VALUES(?,?,?,?)",
                        section, locked.course, locked.term, actor.id);
            } catch (SQLIntegrityConstraintViolationException e) {
                throw new Problem(409, "本学期已选该课程，无法重复选课");
            }
            return "教学班 #" + section;
        });
    }

    public void drop(Object account, int section) throws SQLException {
        write(account, Role.STUDENT, "退课", (db, actor) -> {
            if (!lockSection(db, section).open) throw new Problem(409, "选课已关闭，不能退课");
            if (update(db, "DELETE FROM course_enrollment WHERE section_id = ? AND student_id = ? AND grade IS NULL",
                    section, actor.id) != 1) {
                throw new Problem(409, "未选此班或已录入成绩，不能退课");
            }
            return "教学班 #" + section;
        });
    }

    public void grade(Object account, int section, String student, int grade) throws SQLException {
        write(account, Role.TEACHER, "录入课程成绩", (db, actor) -> {
            if (!lockSection(db, section).teacher.equals(actor.id)) throw new Problem(403, "该教学班不属于你");
            if (grade < 0 || grade > 100) throw new Problem(400, "成绩应为 0 到 100 的整数");
            int changed = update(db, "UPDATE course_enrollment SET grade = ? WHERE section_id = ? AND student_id = ?",
                    grade, section, student);
            if (changed != 1) throw new Problem(409, "该生未选此班或成绩未变化，请核对名单");
            return "教学班 #" + section + " 学号 " + student;
        });
    }

    public Preview preview(Object account, int section, OiGrades grades) throws SQLException {
        Page page = page(account, section);
        return new Preview(actor(account).id, section, grades, grades.match(page.roster()));
    }

    public void importGrades(Object account, Preview preview) throws SQLException {
        write(account, Role.TEACHER, "导入 SSOJ 成绩", (db, actor) -> {
            int section = preview.section();
            if (!actor.id.equals(preview.teacher()) || !lockSection(db, section).teacher.equals(actor.id)) {
                throw new Problem(403, "该教学班不属于你");
            }
            if (!preview.ready()) throw new Problem(409, "请核对名单和已有成绩后重新预览");
            // 预览与确认间不持有连接。确认时从锁定的名单重新匹配，避免覆盖并发录分。
            var rows = preview.grades().match(roster(db, section, actor.id, true));
            if (!rows.equals(preview.rows())) throw new Problem(409, "学生信息或成绩已变化，请重新预览");
            try (var update = db.prepareStatement("""
                    UPDATE course_enrollment SET grade = ?
                    WHERE section_id = ? AND student_id = ? AND grade IS NULL
                    """)) {
                for (var row : rows) {
                    if (!row.writable()) continue;
                    update.setInt(1, row.grade());
                    update.setInt(2, section);
                    update.setString(3, row.id());
                    update.addBatch();
                }
                for (int changed : update.executeBatch()) {
                    if (changed != 1 && changed != Statement.SUCCESS_NO_INFO) {
                        throw new Problem(409, "成绩写入冲突，请重新预览");
                    }
                }
            }
            return "教学班 #" + section + " 竞赛 #" + preview.grades().contestId()
                    + " 满分 " + preview.grades().maxScore() + " 录入 " + preview.pending()
                    + " 人，保留原成绩 " + (rows.size() - preview.pending()) + " 人";
        });
    }

    private LockedSection lockSection(Connection db, int section) throws SQLException {
        String sql = "SELECT course_id, term, teacher_id, capacity, is_open FROM course_section WHERE id = ? FOR UPDATE";
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            ps.setInt(1, section);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new Problem(404, "教学班不存在");
                return new LockedSection(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getBoolean(5));
            }
        }
    }

    private int update(Connection db, String sql, Object... parameters) throws SQLException {
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) ps.setObject(i + 1, parameters[i]);
            return ps.executeUpdate();
        }
    }

    @FunctionalInterface
    private interface Change {
        String apply(Connection db, Actor actor) throws SQLException;
    }

    private void write(Object account, Role required, String action, Change change) throws SQLException {
        Actor actor = actor(account);
        if (actor.role != required) throw new Problem(403, "当前身份不能执行此操作");
        try (Connection db = DBUtil.getConnection()) {
            // 等待班级行锁后必须能看到前一个事务刚提交的选课，不能沿用 MySQL 默认的首次读快照。
            db.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            db.setAutoCommit(false);
            try {
                checkAccount(db, actor);
                String detail = change.apply(db, actor);
                new LogD().insertLog(db, actor.id, actor.role.name().toLowerCase(java.util.Locale.ROOT), action, detail);
                db.commit();
            } catch (RuntimeException | SQLException e) {
                try {
                    db.rollback();
                } catch (SQLException rollback) {
                    e.addSuppressed(rollback);
                }
                throw e;
            }
        }
    }
}
