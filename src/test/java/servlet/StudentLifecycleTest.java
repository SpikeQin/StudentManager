package servlet;

import dao.StudentD;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import util.DBUtil;
import util.ListPage;
import util.PasswordUtil;
import vo.Student;
import vo.Teacher;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Properties;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class StudentLifecycleTest {
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);
    private final HttpSession session = mock(HttpSession.class);
    private Connection db;

    @Before
    public void setUp() throws Exception {
        Properties properties = new Properties();
        try (InputStream config = DBUtil.class.getClassLoader().getResourceAsStream("db.properties")) {
            properties.load(config);
        }
        assertTrue(properties.getProperty("db.url").startsWith("jdbc:h2:mem:"));
        db = DBUtil.getConnection();
        clearTables();
        try (Statement sql = db.createStatement()) {
            sql.execute("""
                CREATE TABLE student (
                    id VARCHAR(50) PRIMARY KEY, password VARCHAR(255) NOT NULL,
                    name VARCHAR(50) NOT NULL, sex VARCHAR(50) NOT NULL,
                    school_date VARCHAR(50) NOT NULL, major VARCHAR(50) NOT NULL, email VARCHAR(50))
                """);
            // 单独限制成绩表，用于模拟第二次写入出错。
            sql.execute("""
                CREATE TABLE score (
                    id VARCHAR(50) PRIMARY KEY CHECK (id <> 'reject'),
                    FOREIGN KEY (id) REFERENCES student(id) ON DELETE CASCADE)
                """);
            sql.execute("""
                CREATE TABLE operation_log (
                    user_id VARCHAR(50), user_type VARCHAR(20), action VARCHAR(100), detail VARCHAR(255))
                """);
        }
        Teacher teacher = new Teacher();
        teacher.setId("T1");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("info")).thenReturn(teacher);
        when(session.getAttribute("csrf_token")).thenReturn("token");
        when(request.getParameter("csrf_token")).thenReturn("token");
        when(request.getParameter("id")).thenReturn("S1");
        when(request.getParameter("name")).thenReturn("学生甲");
        when(request.getContextPath()).thenReturn("/app");
    }

    private void clearTables() throws SQLException {
        assertTrue(db.getMetaData().getURL().startsWith("jdbc:h2:mem:"));
        try (Statement sql = db.createStatement()) {
            sql.execute("DROP TABLE IF EXISTS score");
            sql.execute("DROP TABLE IF EXISTS student");
            sql.execute("DROP TABLE IF EXISTS operation_log");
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

    private String singleValue(String query) throws SQLException {
        try (Statement sql = db.createStatement(); ResultSet rows = sql.executeQuery(query)) {
            assertTrue(rows.next());
            String result = rows.getString(1);
            assertFalse(rows.next());
            return result;
        }
    }

    @Test
    public void matchesLiteralNamesAndExactIdsAndPaginatesOnlyTheCurrentRequest() throws Exception {
        try (Statement sql = db.createStatement()) {
            sql.execute("""
                    INSERT INTO student SELECT LPAD(X, 4, '0'), 'private', '学生_甲', '', '', '', ''
                    FROM SYSTEM_RANGE(1, 25)
                    """);
            sql.execute("INSERT INTO student VALUES ('extra', 'private', '学生乙', '', '', '', '')");
        }
        StudentD dao = new StudentD();
        assertEquals(25, dao.getStudentCount("学生_"));
        assertEquals(0, dao.getStudentCount("%"));
        assertEquals(1, dao.getStudentCount("0003"));
        RequestDispatcher view = mock(RequestDispatcher.class);
        when(request.getRequestDispatcher("/teacher/main.jsp")).thenReturn(view);
        when(request.getParameter("key")).thenReturn(" 学生_ ");
        when(request.getParameter("index")).thenReturn("100001");
        new one_page_student().doGet(request, response);
        verify(view).forward(request, response);
        verify(request).setAttribute("listPage", new ListPage(3, 3));
        verify(request).setAttribute("totalCount", 25);
        verify(request).setAttribute(eq("onePageStudent"), assertArg(value -> {
            List<?> students = (List<?>) value;
            assertEquals(5, students.size());
            Student first = (Student) students.getFirst();
            assertEquals("0021", first.getId());
            assertNull(first.getPassword());
        }));
        verify(session, never()).setAttribute(anyString(), any());
    }

    @Test
    public void savesAndReturnsToTheFilteredStudentPage() throws Exception {
        new StudentD().insertStudent("S1", "test", "学生甲", "", "", "", "");
        when(request.getSession()).thenReturn(session);
        when(request.getParameter("stuno")).thenReturn("S1");
        when(request.getParameter("stuname")).thenReturn("学生乙");
        when(request.getParameter("stusex")).thenReturn("");
        when(request.getParameter("stumajor")).thenReturn("计算机");
        when(request.getParameter("key")).thenReturn("a&b");
        when(request.getParameter("index")).thenReturn("3");
        new update_student().doPost(request, response);
        verify(response).sendRedirect("/app/one_page_student?key=a%26b&index=3");
        assertEquals("学生乙", singleValue("SELECT name FROM student"));
    }

    @Test
    public void creationGivesTeacherARequestOnlyPasswordThatMatchesTheStoredHash() throws Exception {
        RequestDispatcher view = mock(RequestDispatcher.class);
        when(request.getRequestDispatcher("/teacher/main.jsp")).thenReturn(view);
        new add_student().doPost(request, response);

        ArgumentCaptor<String> password = ArgumentCaptor.forClass(String.class);
        verify(request).setAttribute(eq("initialPassword"), password.capture());
        verify(request).setAttribute("createdStudentId", "S1");
        verify(session, never()).setAttribute(anyString(), any());
        verify(response).setHeader("Cache-Control", "no-store");
        verify(response, never()).sendRedirect(anyString());
        verify(view).forward(request, response);
        String hash = singleValue("SELECT password FROM student WHERE id = 'S1'");
        assertNotEquals(password.getValue(), hash);
        assertTrue(PasswordUtil.verifyPassword(password.getValue(), hash));
        assertEquals("S1", singleValue("SELECT id FROM score"));
        assertEquals("学号:S1 姓名:学生甲", singleValue("SELECT detail FROM operation_log"));
    }

    @Test
    public void failedScoreInsertRollsBackStudentRecord() throws Exception {
        assertThrows(SQLException.class, () ->
                new StudentD().insertStudent("reject", "test", "学生甲", "", "", "", ""));
        assertEquals("0", singleValue("SELECT COUNT(*) FROM student"));
        assertEquals("0", singleValue("SELECT COUNT(*) FROM score"));
    }

    @Test
    public void deletionCascadesAndIsLoggedOnce() throws Exception {
        new StudentD().insertStudent("S1", "test", "学生甲", "", "", "", "");
        new delete_student().doPost(request, response);
        verify(response).sendRedirect("/app/one_page_student");
        assertEquals("0", singleValue("SELECT COUNT(*) FROM student"));
        assertEquals("0", singleValue("SELECT COUNT(*) FROM score"));
        assertEquals("删除学生", singleValue("SELECT action FROM operation_log"));
    }

    @Test
    public void deletionRequiresValidCsrfToken() throws Exception {
        new StudentD().insertStudent("S1", "test", "学生甲", "", "", "", "");
        when(request.getParameter("csrf_token")).thenReturn("invalid");
        new delete_student().doPost(request, response);
        verify(response).sendError(eq(403), anyString());
        assertEquals("S1", singleValue("SELECT id FROM student"));
        assertEquals("S1", singleValue("SELECT id FROM score"));
        assertEquals("0", singleValue("SELECT COUNT(*) FROM operation_log"));
    }

    @Test
    public void missingStudentIsNotLoggedAsDeleted() throws Exception {
        new delete_student().doPost(request, response);
        verify(response).sendError(eq(404), anyString());
        assertEquals("0", singleValue("SELECT COUNT(*) FROM operation_log"));
    }
}
