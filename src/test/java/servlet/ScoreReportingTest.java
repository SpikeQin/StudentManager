package servlet;

import dao.ScoreD;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import util.DBUtil;
import util.ListPage;
import vo.Student;
import vo.Teacher;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ScoreReportingTest {
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);
    private final HttpSession session = mock(HttpSession.class);

    @BeforeClass
    public static void setUp() throws Exception {
        try (Connection db = DBUtil.getConnection(); Statement sql = db.createStatement()) {
            assertTrue(db.getMetaData().getURL().startsWith("jdbc:h2:mem:"));
            sql.execute("CREATE TABLE student(id VARCHAR(50) PRIMARY KEY, name VARCHAR(50), major VARCHAR(50))");
            sql.execute("""
                    CREATE TABLE score(id VARCHAR(50) PRIMARY KEY, data_structure VARCHAR(50),
                        operating_system VARCHAR(50), computer_network VARCHAR(50), computer_organization VARCHAR(50))
                    """);
            sql.execute("""
                    INSERT INTO student SELECT LPAD(X, 5, '0'), '学生', '软件工程' FROM SYSTEM_RANGE(1, 10000)
                    """);
            sql.execute("INSERT INTO score SELECT id, '80', NULL, '', '  ' FROM student");
            sql.execute("UPDATE student SET name='=1+1', major='@专业' WHERE id='00001'");
            sql.execute("UPDATE score SET computer_network='=SUM(A1:A2)' WHERE id='00002'");
            sql.execute("INSERT INTO student VALUES ('10001', '甲<&>', '计算机')");
            sql.execute("INSERT INTO score VALUES ('10001', '100', '0', '101', 'abc')");
        }
    }

    @AfterClass
    public static void tearDown() throws Exception {
        try (Connection db = DBUtil.getConnection(); Statement sql = db.createStatement()) {
            assertTrue(db.getMetaData().getURL().startsWith("jdbc:h2:mem:"));
            sql.execute("DROP TABLE IF EXISTS score");
            sql.execute("DROP TABLE IF EXISTS student");
        }
    }

    @Test
    public void statisticsIncludeLastRowAndDistinguishZeroFromMissing() throws Exception {
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute("info")).thenReturn(new Teacher());
        RequestDispatcher view = mock(RequestDispatcher.class);
        when(request.getRequestDispatcher("/teacher/statistics.jsp")).thenReturn(view);
        new score_statistics().doGet(request, response);
        verify(view).forward(request, response);
        verify(request).setAttribute("totalStudents", 10001);
        verify(request).setAttribute(eq("statList"), assertArg(value -> {
            List<?> stats = (List<?>) value;
            assertEquals(4, stats.size());
            score_statistics.SubjectStat data = (score_statistics.SubjectStat) stats.get(0);
            assertEquals(10001, data.count);
            assertEquals(1, data.excellentCount);
            assertEquals(80, data.min);
            assertEquals(100, data.max);
            assertEquals(80.0, data.average(), 0.001);
            score_statistics.SubjectStat os = (score_statistics.SubjectStat) stats.get(1);
            assertEquals(1, os.count);
            assertEquals(0, os.min);
            assertEquals(0, os.max);
            assertEquals(0, ((score_statistics.SubjectStat) stats.get(2)).count);
            assertEquals(0, ((score_statistics.SubjectStat) stats.get(3)).count);
        }));
    }

    @Test
    public void distributionUsesInclusiveBoundariesAndSkipsInvalidValues() {
        score_statistics.SubjectStat stat = new score_statistics.SubjectStat("数据结构");
        for (String value : new String[]{null, "", " -1 ", "101", "80.5", "0", "59", " 60 ",
                "69", "70", "79", "80", "89", "90", "100"}) {
            stat.add(value);
        }
        assertArrayEquals(new int[]{2, 2, 2, 2, 2}, stat.distribution);
        assertEquals(8, stat.passCount);
        assertEquals(2, stat.excellentCount);
        assertEquals(69.6, stat.average(), 0.001);
    }

    @Test
    public void scoreListBoundsThePageAndIsolatesSingleStudentViews() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("info")).thenReturn(new Teacher());
        RequestDispatcher view = mock(RequestDispatcher.class);
        when(request.getRequestDispatcher("/teacher/score.jsp")).thenReturn(view);
        when(request.getParameter("index")).thenReturn("-3");
        one_page_score list = new one_page_score();
        list.doGet(request, response);
        verify(request).setAttribute("listPage", new ListPage(1, 1001));
        verify(request).setAttribute(eq("onePageScore"), argThat(rows -> ((List<?>) rows).size() == 10));
        when(request.getParameter("id")).thenReturn("10001");
        list.doGet(request, response);
        verify(request).setAttribute("singleStudentView", true);
        verify(request).setAttribute(eq("onePageScore"), argThat(rows -> ((List<?>) rows).size() == 1));
        verify(view, times(2)).forward(request, response);
        verify(session, never()).setAttribute(anyString(), any());
    }

    @Test
    public void exportWritesEveryRowAsTypedXlsxCellsWithoutTurningTextIntoFormulas() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("info")).thenReturn(new Teacher());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ServletOutputStream output = new ServletOutputStream() {
            @Override public boolean isReady() { return true; }
            @Override public void setWriteListener(WriteListener listener) {}
            @Override public void write(int value) { bytes.write(value); }
            @Override public void write(byte[] data, int offset, int length) { bytes.write(data, offset, length); }
        };
        when(response.getOutputStream()).thenReturn(output);
        new ScoreExportServlet().doGet(request, response);
        verify(response).setHeader("Cache-Control", "no-store");
        verify(response).setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        verify(response).setHeader("Content-Disposition", "attachment; filename=scores.xlsx");
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertEquals(1, workbook.getNumberOfSheets());
            var sheet = workbook.getSheetAt(0);
            assertEquals(10002, sheet.getPhysicalNumberOfRows());
            assertEquals("学号", sheet.getRow(0).getCell(0).getStringCellValue());
            Row first = sheet.getRow(1);
            assertEquals("00001", first.getCell(0).getStringCellValue());
            assertEquals(CellType.STRING, first.getCell(1).getCellType());
            assertEquals("=1+1", first.getCell(1).getStringCellValue());
            assertEquals("@专业", first.getCell(2).getStringCellValue());
            assertEquals(CellType.NUMERIC, first.getCell(3).getCellType());
            assertEquals(80, first.getCell(3).getNumericCellValue(), 0);
            for (int column = 4; column <= 6; column++) {
                assertNull(first.getCell(column, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL));
            }
            assertEquals(CellType.STRING, sheet.getRow(2).getCell(5).getCellType());
            assertEquals("=SUM(A1:A2)", sheet.getRow(2).getCell(5).getStringCellValue());
            Row last = sheet.getRow(10001);
            assertEquals("10001", last.getCell(0).getStringCellValue());
            assertEquals("甲<&>", last.getCell(1).getStringCellValue());
            assertEquals(100, last.getCell(3).getNumericCellValue(), 0);
            assertEquals(CellType.NUMERIC, last.getCell(4).getCellType());
            assertEquals(0, last.getCell(4).getNumericCellValue(), 0);
            assertEquals("101", last.getCell(5).getStringCellValue());
            assertEquals("abc", last.getCell(6).getStringCellValue());
        }
    }

    @Test
    public void studentsAndAnonymousUsersCannotDownloadClassScores() throws Exception {
        ScoreExportServlet export = new ScoreExportServlet();
        export.doGet(request, response);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("info")).thenReturn(new Student());
        export.doGet(request, response);
        verify(response, times(2)).sendError(eq(403), anyString());
        verify(response, never()).getOutputStream();
    }

    @Test
    public void missingGradeRecordCannotBeReportedAsSaved() throws Exception {
        assertFalse(new ScoreD().updateScoreInfo("missing", "1", "2", "3", "4"));
    }
}
