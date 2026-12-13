package servlet;

import dao.CourseD;
import dao.CourseD.Problem;
import dao.OiGrades;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;
import org.h2.tools.RunScript;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import util.DBUtil;
import vo.Student;
import vo.Teacher;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.*;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** 对增量 SQL 与真实 JDBC 事务做回归。所有并发请求通过独立连接执行。 */
public class CourseSelectionTest {
    private final CourseD courses = new CourseD();
    private final Teacher admin = teacher("A", "admin");
    private final Teacher instructor = teacher("T1", "teacher");
    private final Teacher other = teacher("T2", "teacher");
    private Connection db;

    private static Teacher teacher(String id, String role) {
        Teacher t = new Teacher();
        t.setId(id);
        t.setRole(role);
        return t;
    }

    private static Student student(int i) {
        Student s = new Student();
        s.setId("S" + i);
        return s;
    }

    @Before
    public void setUp() throws Exception {
        var config = new Properties();
        try (var source = DBUtil.class.getClassLoader().getResourceAsStream("db.properties")) {
            config.load(source);
        }
        assertTrue(config.getProperty("db.url").startsWith("jdbc:h2:mem:"));
        db = DBUtil.getConnection();
        clearTables();
        try (var sql = db.createStatement()) {
            sql.execute("CREATE TABLE student(id VARCHAR(50) PRIMARY KEY, name VARCHAR(50))");
            sql.execute("CREATE TABLE teacher(id VARCHAR(50) PRIMARY KEY, name VARCHAR(50), role VARCHAR(20))");
            sql.execute("CREATE TABLE course(id INT PRIMARY KEY AUTO_INCREMENT, name VARCHAR(100) NOT NULL)");
            sql.execute("CREATE TABLE operation_log(user_id VARCHAR(50), user_type VARCHAR(20), action VARCHAR(100), detail VARCHAR(255))");
            sql.execute("INSERT INTO teacher VALUES('A','管理员','admin'),('T1','教师甲','teacher'),('T2','教师乙','teacher')");
            for (int i = 0; i < 20; i++) sql.execute("INSERT INTO student VALUES('S" + i + "','学生" + i + "')");
        }
        try (var sql = Files.newBufferedReader(Path.of("sql/01_course_selection.sql"))) {
            RunScript.execute(db, sql);
        }
        courses.createCourse(admin, "数据库原理");
    }

    private void clearTables() throws SQLException {
        assertTrue(db.getMetaData().getURL().startsWith("jdbc:h2:mem:"));
        try (var sql = db.createStatement()) {
            for (String table : List.of("course_enrollment", "course_section", "course", "student", "teacher", "operation_log")) {
                sql.execute("DROP TABLE IF EXISTS " + table);
            }
        }
    }

    @After
    public void tearDown() throws SQLException {
        if (db != null) {
            try (Connection connection = db) {
                clearTables();
            }
        }
    }

    private int value(String query) throws SQLException {
        try (var ps = db.createStatement(); var rows = ps.executeQuery(query)) {
            assertTrue(rows.next());
            return rows.getInt(1);
        }
    }

    private int section(Teacher owner, String term, int capacity) throws SQLException {
        courses.createSection(admin, 1, term, owner.getId(), capacity);
        return value("SELECT MAX(id) FROM course_section");
    }

    @FunctionalInterface
    interface Work {
        void perform(int i) throws Exception;
    }

    private List<Integer> race(int count, Work action) throws Exception {
        var start = new CyclicBarrier(count);
        var outcomes = new ArrayList<Integer>();
        try (var executor = Executors.newFixedThreadPool(count)) {
            var results = new ArrayList<Future<Integer>>();
            for (int i = 0; i < count; i++) {
                int id = i;
                results.add(executor.submit(() -> {
                    start.await(15, TimeUnit.SECONDS);
                    try {
                        action.perform(id);
                        return 200;
                    } catch (Problem rejected) {
                        return rejected.status();
                    }
                }));
            }
            for (var task : results) outcomes.add(task.get(30, TimeUnit.SECONDS));
        }
        return outcomes;
    }

    private void assertStatus(int expected, org.junit.function.ThrowingRunnable action) {
        assertEquals(expected, assertThrows(Problem.class, action).status());
    }

    @Test
    public void twentyStudentsCompeteForThreeSeats() throws Exception {
        int section = section(instructor, "2026-秋", 3);
        List<Integer> outcomes = race(20, i -> courses.enroll(student(i), section));
        assertEquals(3, outcomes.stream().filter(code -> code == 200).count());
        assertEquals(17, outcomes.stream().filter(code -> code == 409).count());
        assertEquals(3, value("SELECT COUNT(*) FROM course_enrollment"));
        assertEquals(3, value("SELECT COUNT(*) FROM operation_log WHERE action='选课' AND user_type='student'"));
        assertEquals(3, courses.page(instructor, section).roster().size());
    }

    @Test
    public void sameCourseAcrossTwoTeachersCanBeTakenOnlyOncePerTerm() throws Exception {
        int first = section(instructor, "2026-秋", 30);
        int second = section(other, "2026-秋", 30);
        List<Integer> outcomes = race(12, i -> courses.enroll(student(0), i % 2 == 0 ? first : second));
        assertEquals(1, outcomes.stream().filter(code -> code == 200).count());
        assertEquals(11, outcomes.stream().filter(code -> code == 409).count());
        assertEquals(1, value("SELECT COUNT(*) FROM course_enrollment"));
        var classes = courses.page(student(0), null).sections();
        assertEquals(1, classes.stream().filter(CourseD.Section::selected).count());
        assertEquals(1, classes.stream().filter(CourseD.Section::inOtherClass).count());
        courses.enroll(student(0), section(instructor, "2027-春", 30));
        assertEquals(2, value("SELECT COUNT(*) FROM course_enrollment"));
    }

    @Test
    public void concurrentDropsReleaseOneSeatAndAClosedClassRejectsChanges() throws Exception {
        int id = section(instructor, "2026-秋", 1);
        courses.enroll(student(0), id);
        courses.setOpen(admin, id, false);
        assertStatus(409, () -> courses.drop(student(0), id));
        assertStatus(409, () -> courses.enroll(student(1), id));
        courses.setOpen(admin, id, true);
        var outcomes = race(8, i -> courses.drop(student(0), id));
        assertEquals(1, outcomes.stream().filter(code -> code == 200).count());
        assertEquals(7, outcomes.stream().filter(code -> code == 409).count());
        courses.enroll(student(1), id);
        assertEquals(1, value("SELECT COUNT(*) FROM course_enrollment WHERE student_id='S1'"));
        assertEquals(1, value("SELECT COUNT(*) FROM operation_log WHERE action='退课'"));
    }

    @Test
    public void gradeAndDropCannotBothCommit() throws Exception {
        int id = section(instructor, "2026-秋", 2);
        courses.enroll(student(0), id);
        var outcomes = race(2, i -> {
            if (i == 0) courses.grade(instructor, id, "S0", 90);
            else courses.drop(student(0), id);
        });
        assertTrue(outcomes.containsAll(List.of(200, 409)));
        assertEquals(1, value("SELECT COUNT(*) FROM operation_log WHERE action IN ('退课','录入课程成绩')"));
        assertEquals(outcomes.get(0) == 200 ? 1 : 0, value("SELECT COUNT(*) FROM course_enrollment WHERE grade=90"));
    }

    @Test
    public void onlyOwnersCanReadRostersAndWriteGradesAndStudentsSeeOnlyTheirOwn() throws Exception {
        int id = section(instructor, "2026-秋", 2);
        courses.enroll(student(0), id);
        assertTrue(courses.page(other, null).sections().isEmpty());
        assertStatus(403, () -> courses.page(other, id));
        assertStatus(403, () -> courses.page(student(0), id));
        assertStatus(403, () -> courses.grade(other, id, "S0", 60));
        assertStatus(403, () -> courses.grade(admin, id, "S0", 60));
        assertStatus(403, () -> courses.grade(student(0), id, "S0", 60));
        assertStatus(409, () -> courses.grade(instructor, id, "S1", 80));
        assertStatus(400, () -> courses.grade(instructor, id, "S0", 101));
        assertStatus(400, () -> courses.grade(instructor, id, "S0", -1));
        courses.grade(instructor, id, "S0", 0);
        assertEquals(Integer.valueOf(0), courses.page(student(0), null).sections().getFirst().grade());
        assertNull(courses.page(student(1), null).sections().getFirst().grade());
        assertStatus(409, () -> courses.drop(student(0), id));
        courses.grade(instructor, id, "S0", 100);
        assertEquals(Integer.valueOf(100), courses.page(instructor, id).roster().getFirst().grade());
    }

    private static final String OI_EXPORT = """
            {"contestId":19,"title":"算法作业","maxScore":200,"rows":[
              {"username":"S0","score":151},{"username":"S1","score":0},{"username":"S2","score":200}
            ]}""";

    private static OiGrades read(String source) throws IOException {
        return OiGrades.read(new ByteArrayInputStream(source.getBytes(StandardCharsets.UTF_8)));
    }

    private int populated() throws SQLException {
        int id = section(instructor, "2026-秋", 3);
        for (int i = 0; i < 3; i++) courses.enroll(student(i), id);
        return id;
    }

    @Test
    public void oiGradesPreserveExistingScoresAndLeadToOneAuditRecord() throws Exception {
        int id = populated();
        courses.grade(instructor, id, "S2", 60);
        var preview = courses.preview(instructor, id, read(OI_EXPORT));
        assertTrue(preview.ready());
        assertEquals(2, preview.pending());
        assertEquals(1, value("SELECT COUNT(*) FROM course_enrollment WHERE grade IS NOT NULL"));
        courses.importGrades(instructor, preview);
        assertEquals(List.of(76, 0, 60), courses.page(instructor, id).roster().stream().map(CourseD.Member::grade).toList());
        assertStatus(409, () -> courses.importGrades(instructor, preview));
        assertFalse(courses.preview(instructor, id, read(OI_EXPORT)).ready());
        assertEquals(1, value("SELECT COUNT(*) FROM operation_log WHERE action='导入 SSOJ 成绩' AND user_id='T1'"));
    }

    @Test
    public void mismatchedAccountsUnknownStudentsAndWrongTeachersCannotImport() throws Exception {
        int id = populated();
        var grades = read(OI_EXPORT);
        assertStatus(403, () -> courses.preview(other, id, grades));
        assertStatus(403, () -> courses.preview(student(0), id, grades));
        assertStatus(403, () -> courses.preview(admin, id, grades));
        var preview = courses.preview(instructor, id, grades);
        assertStatus(403, () -> courses.importGrades(other, preview));
        var unknown = courses.preview(instructor, id, read(OI_EXPORT.replace("S2", "000023")));
        assertEquals("000023", unknown.rows().getLast().id());
        assertEquals(1, unknown.unknown());
        assertStatus(409, () -> courses.importGrades(instructor, unknown));
        courses.drop(student(2), id);
        assertStatus(409, () -> courses.importGrades(instructor, preview));
        assertEquals(0, value("SELECT COUNT(*) FROM course_enrollment WHERE grade IS NOT NULL"));
    }

    @Test
    public void concurrentOiImportAndAuditFailureAreAtomic() throws Exception {
        int id = populated();
        var preview = courses.preview(instructor, id, read(OI_EXPORT));
        try (var sql = db.createStatement()) {
            sql.execute("ALTER TABLE operation_log ADD CONSTRAINT reject_oi CHECK (action <> '导入 SSOJ 成绩')");
            assertThrows(SQLException.class, () -> courses.importGrades(instructor, preview));
            assertEquals(0, value("SELECT COUNT(*) FROM course_enrollment WHERE grade IS NOT NULL"));
            sql.execute("ALTER TABLE operation_log DROP CONSTRAINT reject_oi");
        }
        assertTrue(race(2, i -> courses.importGrades(instructor, preview)).containsAll(List.of(200, 409)));
        assertEquals(3, value("SELECT COUNT(*) FROM course_enrollment WHERE grade IS NOT NULL"));
        assertEquals(1, value("SELECT COUNT(*) FROM operation_log WHERE action='导入 SSOJ 成绩'"));
    }

    @Test
    public void rejectAmbiguousOrOutOfRangeOiData() {
        for (String malformed : List.of(OI_EXPORT.replace("S0", "S1"), OI_EXPORT.replace("\"S2\"", "123"),
                OI_EXPORT.replace("151", "-1"), OI_EXPORT.replace("151", "201"), OI_EXPORT.replace("151", "1.5"),
                OI_EXPORT.replace("151", "\"151\""), OI_EXPORT.replace("151", "151,\"score\":1"),
                OI_EXPORT.replace("\"maxScore\":200", "\"maxScore\":0"), OI_EXPORT + "{}", "{}")) {
            assertStatus(400, () -> read(malformed));
        }
        assertStatus(413, () -> read(" ".repeat(OiGrades.MAX_BYTES + 1)));
    }

    @Test
    public void servletUsesJustOneServerSidePreviewAndIgnoresPostedGrades() throws Exception {
        int id = populated();
        var servlet = new CourseServlet();
        var request = mock(HttpServletRequest.class);
        var response = mock(HttpServletResponse.class);
        var session = mock(HttpSession.class);
        var file = mock(Part.class);
        var attributes = new HashMap<String, Object>();
        attributes.put("info", instructor);
        attributes.put("csrf_token", "valid");
        when(session.getAttribute(anyString())).thenAnswer(call -> attributes.get(call.getArgument(0)));
        doAnswer(call -> attributes.put(call.getArgument(0), call.getArgument(1))).when(session).setAttribute(anyString(), any());
        doAnswer(call -> attributes.remove(call.getArgument(0))).when(session).removeAttribute(anyString());
        when(request.getSession(false)).thenReturn(session);
        when(request.getParameter("csrf_token")).thenAnswer(call -> attributes.get("csrf_token"));
        when(request.getParameter("sectionId")).thenReturn(Integer.toString(id));
        when(request.getParameter("action")).thenReturn("oiPreview", "oiImport");
        when(request.getPart("grades")).thenReturn(file);
        byte[] bytes = OI_EXPORT.getBytes(StandardCharsets.UTF_8);
        when(file.getSize()).thenReturn((long) bytes.length);
        when(file.getInputStream()).thenReturn(new ByteArrayInputStream(bytes));
        when(request.getRequestDispatcher("/WEB-INF/courses.jsp")).thenReturn(mock(RequestDispatcher.class));
        when(request.getContextPath()).thenReturn("/app");
        servlet.doPost(request, response);
        assertEquals(0, value("SELECT COUNT(*) FROM course_enrollment WHERE grade IS NOT NULL"));
        var token = ArgumentCaptor.forClass(String.class);
        verify(request).setAttribute(eq("previewId"), token.capture());
        when(request.getParameter("previewId")).thenReturn("wrong", token.getValue());
        when(request.getParameter("grade")).thenReturn("99");
        servlet.doPost(request, response);
        verify(response).setStatus(409);
        servlet.doPost(request, response);
        verify(response).sendRedirect("/app/courses?ok=oiImport&sectionId=" + id + "#roster");
        attributes.put("csrf_token", "again");
        servlet.doPost(request, response);
        verify(response, times(2)).setStatus(409);
        assertEquals(76, value("SELECT grade FROM course_enrollment WHERE student_id='S0'"));
    }

    @Test
    public void adminChecksTeacherCapacityTermAndDuplicates() throws Exception {
        assertStatus(403, () -> courses.createCourse(instructor, "新增课程"));
        assertStatus(403, () -> courses.createCourse(teacher("T1", "admin"), "新增课程"));
        assertStatus(409, () -> courses.createCourse(admin, " 数据库原理 "));
        assertStatus(400, () -> courses.createSection(admin, 1, "2026-秋", "A", 15));
        assertStatus(400, () -> courses.createSection(admin, 1, "2026", "T1", 15));
        assertStatus(400, () -> courses.createSection(admin, 1, "2026-秋", "T1", 0));
        int id = section(instructor, "2026-秋", 15);
        assertStatus(409, () -> section(instructor, "2026-秋", 20));
        assertStatus(403, () -> courses.setOpen(instructor, id, false));
        assertStatus(403, () -> courses.enroll(instructor, id));
        assertEquals(1, courses.page(admin, null).sections().size());
        assertEquals(2, courses.page(admin, null).teachers().size());
    }

    @Test
    public void auditFailureRollsBackEnrollment() throws Exception {
        int id = section(instructor, "2026-秋", 4);
        try (var sql = db.createStatement()) {
            sql.execute("ALTER TABLE operation_log ADD CONSTRAINT fail_enroll CHECK (action <> '选课')");
        }
        assertThrows(SQLException.class, () -> courses.enroll(student(0), id));
        assertEquals(0, value("SELECT COUNT(*) FROM course_enrollment"));
    }

    @Test
    public void servletChecksSessionAndTokenThenUsesSessionStudentOnly() throws Exception {
        int id = section(instructor, "2026-秋", 4);
        var servlet = new CourseServlet();
        var request = mock(HttpServletRequest.class);
        var response = mock(HttpServletResponse.class);
        var session = mock(HttpSession.class);
        var view = mock(RequestDispatcher.class);
        when(request.getContextPath()).thenReturn("/app");
        servlet.doGet(request, response);
        verify(response).sendRedirect("/app/login.jsp");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("info")).thenReturn(student(0));
        when(session.getAttribute("csrf_token")).thenReturn("valid");
        when(request.getParameter("action")).thenReturn("enroll");
        when(request.getParameter("sectionId")).thenReturn(String.valueOf(id));
        when(request.getParameter("studentId")).thenReturn("S1");
        servlet.doPost(request, response);
        verify(response).sendError(eq(403), anyString());
        assertEquals(0, value("SELECT COUNT(*) FROM course_enrollment"));
        when(request.getParameter("csrf_token")).thenReturn("valid");
        servlet.doPost(request, response);
        verify(response).sendRedirect("/app/courses?ok=enroll");
        assertEquals(1, value("SELECT COUNT(*) FROM course_enrollment WHERE student_id='S0'"));
        when(request.getParameter("sectionId")).thenReturn(null);
        when(request.getRequestDispatcher("/WEB-INF/courses.jsp")).thenReturn(view);
        servlet.doGet(request, response);
        verify(view).forward(request, response);
        var page = ArgumentCaptor.forClass(CourseD.Page.class);
        verify(request).setAttribute(eq("coursePage"), page.capture());
        assertTrue(page.getValue().sections().getFirst().selected());
        assertTrue(page.getValue().roster().isEmpty());
    }
}
