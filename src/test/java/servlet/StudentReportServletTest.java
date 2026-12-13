package servlet;

import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;
import dao.ScoreD;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.Test;
import vo.Student;
import vo.Teacher;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class StudentReportServletTest {
    private final ScoreD scores = mock(ScoreD.class);
    private final StudentReportServlet servlet = new StudentReportServlet(scores);
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);
    private final HttpSession session = mock(HttpSession.class);

    private void signIn() {
        Student student = new Student();
        student.setId("202412211214");
        student.setName("旧姓名");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("info")).thenReturn(student);
    }

    @Test
    public void requiresStudentSessionBeforeQuerying() throws Exception {
        servlet.doGet(request, response);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("info")).thenReturn(new Teacher());
        servlet.doGet(request, response);
        verify(response, times(2)).sendError(eq(403), anyString());
        verifyNoInteractions(scores);
        verify(response, never()).getOutputStream();
    }

    @Test
    public void missingRecordDoesNotDownloadAnEmptyPdf() throws Exception {
        signIn();
        servlet.doGet(request, response);
        verify(response).sendError(eq(404), anyString());
        verify(response, never()).getOutputStream();
    }

    @Test
    public void queryFailureDoesNotStartTheDownload() throws Exception {
        signIn();
        when(scores.findWithIdWithStudent(anyString())).thenThrow(new SQLException());
        assertThrows(ServletException.class, () -> servlet.doGet(request, response));
        verify(response, never()).setContentType("application/pdf");
        verify(response, never()).getOutputStream();
    }

    @Test
    public void usesCurrentDatabaseValuesAndIgnoresLegacyUrlFields() throws Exception {
        ServletConfig config = mock(ServletConfig.class);
        ServletContext context = mock(ServletContext.class);
        when(config.getServletContext()).thenReturn(context);
        when(context.getResourceAsStream("/resources/font/msyh.ttf"))
                .thenReturn(Files.newInputStream(Path.of("src/main/webapp/resources/font/msyh.ttf")));
        servlet.init(config);
        signIn();
        when(request.getParameter("id")).thenReturn("other");
        when(request.getParameter("dataStructure")).thenReturn("99");

        ScoreD.ScoreWithStudent record = new ScoreD.ScoreWithStudent();
        record.setId("202412211214");
        record.setStudentName("学生甲");
        record.setStudentMajor("软件工程");
        record.setDataStructure("0");
        record.setOperatingSystem(null);
        record.setComputerNetwork("");
        record.setComputerOrganization("100");
        when(scores.findWithIdWithStudent(record.getId())).thenReturn(record);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ServletOutputStream output = mock(ServletOutputStream.class);
        when(response.getOutputStream()).thenReturn(output);
        doAnswer(call -> {
            bytes.write((byte[]) call.getArgument(0), call.getArgument(1), call.getArgument(2));
            return null;
        }).when(output).write(any(byte[].class), anyInt(), anyInt());

        servlet.doGet(request, response);
        verify(request, never()).getParameter(anyString());
        verify(response).setHeader("Cache-Control", "no-store");
        verify(response).setContentType("application/pdf");
        verify(response).setContentLength(bytes.size());
        PdfReader reader = new PdfReader(bytes.toByteArray());
        try {
            assertEquals(1, reader.getNumberOfPages());
            String text = PdfTextExtractor.getTextFromPage(reader, 1).replaceAll("\\s+", " ");
            assertTrue(text, text.contains("成绩单"));
            assertTrue(text, text.contains("202412211214 学生甲 软件工程 0 100"));
            assertFalse(text, text.contains("99"));
            assertFalse(text, text.contains("旧姓名"));
        } finally {
            reader.close();
        }
    }
}
