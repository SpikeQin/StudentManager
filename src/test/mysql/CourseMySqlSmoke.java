import dao.CourseD;
import dao.OiGrades;
import dao.ScoreD;
import util.DBUtil;
import vo.Student;
import vo.Teacher;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 独立进程验证 WAR 内的 JDBC 实现，只在 CI 专用空库运行。 */
public class CourseMySqlSmoke {
    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    private static Teacher teacher(String id, String role) {
        var account = new Teacher();
        account.setId(id);
        account.setRole(role);
        return account;
    }

    private static Student student(String id) {
        var account = new Student();
        account.setId(id);
        return account;
    }

    public static void main(String[] args) throws Exception {
        try {
            run();
        } finally {
            DBUtil.close();
        }
    }

    private static void run() throws Exception {
        try (var db = DBUtil.getConnection(); var sql = db.createStatement()) {
            check(db.getMetaData().getDatabaseProductName().equals("MySQL")
                    && db.getMetaData().getDatabaseMajorVersion() == 8, "Expected MySQL 8");
            // 标记表只由 CI 在专用实例内创建。普通数据库缺失标记时，程序在第一次写入前停止。
            try (var rows = sql.executeQuery("SELECT COUNT(*) FROM ci_test_marker")) {
                check(rows.next() && rows.getInt(1) == 0, "Expected fresh CI schema");
            }
            sql.execute("INSERT INTO ci_test_marker VALUES (1)");
            try (var add = db.prepareStatement(
                    "INSERT INTO student(id, name, sex, school_date, major) VALUES (?, '合成学生', '', '', '')")) {
                for (int i = 0; i < 20; i++) {
                    add.setString(1, "CI-" + i);
                    add.addBatch();
                }
                add.executeBatch();
            }
            System.out.println("MySQL " + db.getMetaData().getDatabaseProductVersion());
        }
        CourseD courses = new CourseD();
        Teacher admin = teacher("ztw", "admin");
        Teacher instructor = teacher("tea001", "teacher");
        courses.createCourse(admin, "并发选课测试");
        int course = courses.page(admin, null).courses().stream()
                .filter(c -> c.name().equals("并发选课测试")).mapToInt(c -> Integer.parseInt(c.id())).findFirst().orElseThrow();
        courses.createSection(admin, course, "2026-秋", instructor.getId(), 3);
        int section = courses.page(instructor, null).current().id();
        var gate = new CyclicBarrier(20);
        List<Future<Integer>> results = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 20; i++) {
                var candidate = student("CI-" + i);
                results.add(executor.submit(() -> {
                    gate.await(15, TimeUnit.SECONDS);
                    try {
                        courses.enroll(candidate, section);
                        return 1;
                    } catch (CourseD.Problem rejected) {
                        if (rejected.status() != 409) throw rejected;
                        return 0;
                    }
                }));
            }
            int accepted = 0;
            for (var result : results) accepted += result.get(30, TimeUnit.SECONDS);
            check(accepted == 3, "Unexpected number of accepted students");
        }
        var roster = courses.page(instructor, section).roster();
        check(roster.size() == 3, "Wrong roster size");
        String id = roster.getFirst().id();
        try {
            courses.grade(teacher("tea002", "teacher"), section, id, 88);
            throw new AssertionError("Wrong instructor wrote a grade");
        } catch (CourseD.Problem rejected) {
            check(rejected.status() == 403, "Unexpected instructor status");
        }
        courses.grade(instructor, section, id, 0);
        check(courses.page(student(id), null).sections().getFirst().grade() == 0, "Missing zero grade");
        courses.drop(student(roster.get(1).id()), section);
        check(courses.page(instructor, section).roster().size() == 2, "Withdrawal failed");
        String other = roster.getLast().id();
        String json = """
                {"contestId":1,"title":"OI CI","maxScore":200,
                 "rows":[{"username":"%s","score":200},{"username":"%s","score":151}]}
                """.formatted(id, other);
        OiGrades sheet = OiGrades.read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
        CourseD.Preview preview = courses.preview(instructor, section, sheet);
        check(preview.ready() && preview.pending() == 1, "Unexpected OI grade preview");
        courses.importGrades(instructor, preview);
        check(courses.page(student(id), null).sections().getFirst().grade() == 0, "OI overwrote a recorded grade");
        check(courses.page(student(other), null).sections().getFirst().grade() == 76, "OI scaling failed");
        check(!courses.preview(instructor, section, sheet).ready(), "Repeated OI import was allowed");
        System.out.println("OI preview, percentage rounding, duplicate prevention and grade preservation passed.");
        AtomicInteger legacy = new AtomicInteger();
        new ScoreD().forEachWithStudent(row -> legacy.incrementAndGet());
        check(legacy.get() == 7, "Legacy score records changed");
        System.out.println("20 attempts, 3 seats, 17 conflicts. Ownership, grade, drop and legacy scores passed.");
    }
}
