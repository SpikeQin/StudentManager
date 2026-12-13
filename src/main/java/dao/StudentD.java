package dao;

import util.DBUtil;
import util.PasswordUtil;
import vo.Student;
import java.sql.*;
import java.util.ArrayList;

/**
 * 学生数据访问层 — 操作 student 表
 *
 * <p>职责：登录验证（含自动密码升级）、学生增删改查、分页、模糊搜索。
 * <br>全部使用 PreparedStatement 参数化查询，防 SQL 注入。
 */
public class StudentD {

    /**
     * 验证学生登录。
     * <br>密码匹配成功后，若为旧版明文密码则自动升级为 PBKDF2 哈希。
     *
     * @param user     学号
     * @param password 明文密码
     * @return 验证通过返回 Student 对象，失败返回 null
     */
    public Student checkAccount(String user, String password) throws Exception {
        String sql = "select * from student where id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, user);
            try (ResultSet rs = ps.executeQuery()) {
                Student stu = getStudent(rs);
                if (stu != null && PasswordUtil.verifyPassword(password, stu.getPassword())) {
                    // 旧版明文密码 → 安全哈希
                    if (PasswordUtil.needsRehash(stu.getPassword())) {
                        String hash = PasswordUtil.hashPassword(password);
                        updateStudentPasswordInternal(conn, user, hash);
                        stu.setPassword(hash);
                    }
                    return stu;
                }
                return null;
            }
        }
    }

    /**
     * 在同一事务内创建学生档案和空成绩记录。
     * @return 两条记录均写入成功时返回 true
     */
    public boolean insertStudent(String id, String password, String name, String sex,
                                  String school_date, String major, String email) throws Exception {
        String hash = PasswordUtil.hashPassword(password);
        String sql = "insert into student(id, password, name, sex, school_date, major, email) values(?,?,?,?,?,?,?)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement student = conn.prepareStatement(sql);
             PreparedStatement score = conn.prepareStatement("insert into score(id) values(?)")) {
            student.setString(1, id);
            student.setString(2, hash);
            student.setString(3, name);
            student.setString(4, sex);
            student.setString(5, school_date);
            student.setString(6, major);
            student.setString(7, email);
            score.setString(1, id);
            conn.setAutoCommit(false);
            try {
                if (student.executeUpdate() != 1 || score.executeUpdate() != 1) {
                    conn.rollback();
                    return false;
                }
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException failure) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    /**
     * 删除学生。成绩由 fk_score_student 外键级联删除。
     * @param id 学号
     * @return true 表示删除成功
     */
    public boolean deleteStudent(String id) throws Exception {
        String sql = "delete from student where id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            return ps.executeUpdate() == 1;
        }
    }

    private static final String SEARCH = " WHERE id = ? OR name LIKE ? ESCAPE '!'";

    private void bindSearch(PreparedStatement ps, String key) throws SQLException {
        ps.setString(1, key);
        String literal = key.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        ps.setString(2, "%" + literal + "%");
    }

    /** 学号精确匹配或姓名包含关键词，查询和总数使用相同过滤条件。 */
    public ArrayList<Student> getOnePage(int page, int size, String key) throws SQLException {
        String sql = "SELECT id, name, sex, school_date, major, email FROM student"
                + (key.isBlank() ? "" : SEARCH) + " ORDER BY id LIMIT ?, ?";
        ArrayList<Student> rows = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (!key.isBlank()) bindSearch(ps, key);
            int offset = key.isBlank() ? 1 : 3;
            ps.setLong(offset, (long) (page - 1) * size);
            ps.setInt(offset + 1, size);
            try (ResultSet rs = ps.executeQuery()) {
                getMoreStudent(rows, rs);
            }
        }
        return rows;
    }

    public int getStudentCount() throws SQLException {
        return getStudentCount("");
    }

    public int getStudentCount(String key) throws SQLException {
        String sql = "SELECT COUNT(*) FROM student" + (key.isBlank() ? "" : SEARCH);
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (!key.isBlank()) bindSearch(ps, key);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /**
     * 更新学生基本信息（姓名、性别、专业）
     */
    public boolean updateStudentInfo(String id, String name, String sex, String major) throws SQLException {
        String sql = "update student set name=?, sex=?, major=? where id=?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, sex);
            ps.setString(3, major);
            ps.setString(4, id);
            return ps.executeUpdate() == 1;
        }
    }

    /**
     * 更新密码（自动哈希）
     */
    public void updateStudentPassword(String id, String password) throws Exception {
        String sql = "update student set password=? where id=?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, PasswordUtil.hashPassword(password));
            ps.setString(2, id);
            ps.executeUpdate();
        }
    }

    /**
     * 更新邮箱
     */
    public void updateStudentEmail(String id, String email) throws Exception {
        String sql = "update student set email=? where id=?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, id);
            ps.executeUpdate();
        }
    }

    /** @see #updateStudentEmail(String, String) */
    public void updateEmail(String id, String email) throws Exception {
        updateStudentEmail(id, email);
    }

    /** @see #updateStudentPassword(String, String) */
    public void updatePassword(String id, String password) throws Exception {
        updateStudentPassword(id, password);
    }

    /** 内部方法：在已有连接中更新密码（用于自动升级旧密码时复用外部连接） */
    private void updateStudentPasswordInternal(Connection conn, String id, String hashedPassword) throws SQLException {
        String sql = "update student set password=? where id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, hashedPassword);
            ps.setString(2, id);
            ps.executeUpdate();
        }
    }

    /** 从 ResultSet 构建 Student（含密码，仅用于登录验证） */
    private Student getStudent(ResultSet rs) throws SQLException {
        Student stu = null;
        if (rs.next()) {
            stu = new Student();
            stu.setId(rs.getString("id"));
            stu.setPassword(rs.getString("password"));
            stu.setName(rs.getString("name"));
            stu.setSex(rs.getString("sex"));
            stu.setSchool_date(rs.getString("school_date"));
            stu.setMajor(rs.getString("major"));
            stu.setEmail(rs.getString("email"));
        }
        return stu;
    }

    /** 从 ResultSet 批量构建 Student 列表（不含密码，减少敏感数据暴露） */
    private void getMoreStudent(ArrayList<Student> al, ResultSet rs) throws SQLException {
        while (rs.next()) {
            Student stu = new Student();
            stu.setId(rs.getString("id"));
            stu.setName(rs.getString("name"));
            stu.setSex(rs.getString("sex"));
            stu.setSchool_date(rs.getString("school_date"));
            stu.setMajor(rs.getString("major"));
            stu.setEmail(rs.getString("email"));
            al.add(stu);
        }
    }
}
