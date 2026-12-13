package servlet;

import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import dao.ScoreD;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import vo.Student;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

/** 保留原下载地址。学号只从登录会话读取，姓名、专业和成绩均在下载时查询。 */
@WebServlet("/student/pdf.jsp")
public class StudentReportServlet extends HttpServlet {
    private final ScoreD scores;
    private transient BaseFont reportFont;

    public StudentReportServlet() {
        this(new ScoreD());
    }

    StudentReportServlet(ScoreD scores) {
        this.scores = scores;
    }

    @Override
    public void init() throws ServletException {
        // 字体文件约 15 MB，每个 Servlet 实例只加载一次，同时支持未解压的 WAR。
        try (InputStream font = getServletContext().getResourceAsStream("/resources/font/msyh.ttf")) {
            if (font == null) throw new ServletException("缺少成绩单字体");
            reportFont = BaseFont.createFont("msyh.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED,
                    false, font.readAllBytes(), null);
        } catch (DocumentException | IOException e) {
            throw new ServletException("成绩单字体加载失败", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("info") instanceof Student student)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "请使用学生账号登录");
            return;
        }

        ScoreD.ScoreWithStudent record;
        try {
            record = scores.findWithIdWithStudent(student.getId());
        } catch (Exception e) {
            throw new ServletException("成绩查询失败", e);
        }
        if (record == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "暂无成绩记录");
            return;
        }

        ByteArrayOutputStream report = new ByteArrayOutputStream();
        try {
            writeReport(record, report);
        } catch (DocumentException e) {
            throw new ServletException("成绩单生成失败", e);
        }
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=report.pdf");
        response.setContentLength(report.size());
        report.writeTo(response.getOutputStream());
    }

    private void writeReport(ScoreD.ScoreWithStudent record, ByteArrayOutputStream output)
            throws DocumentException {
        Document document = new Document(PageSize.A4);
        PdfWriter.getInstance(document, output);
        document.open();
        Paragraph title = new Paragraph("成绩单", new Font(reportFont, 16));
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(20);
        document.add(title);

        PdfPTable table = new PdfPTable(new float[]{95, 55, 81, 61, 61, 72, 95});
        table.setWidthPercentage(100);
        Font font = new Font(reportFont, 11);
        for (String label : new String[]{"学号", "姓名", "专业"}) {
            PdfPCell header = cell(label, font);
            header.setRowspan(2);
            table.addCell(header);
        }
        PdfPCell group = cell("成绩", font);
        group.setColspan(4);
        table.addCell(group);
        for (String subject : new String[]{"数据结构", "操作系统", "计算机网络", "计算机组成原理"}) {
            table.addCell(cell(subject, font));
        }
        table.addCell(cell(record.getId(), font));
        table.addCell(cell(record.getStudentName(), font));
        table.addCell(cell(record.getStudentMajor(), font));
        table.addCell(cell(record.getDataStructure(), font));
        table.addCell(cell(record.getOperatingSystem(), font));
        table.addCell(cell(record.getComputerNetwork(), font));
        table.addCell(cell(record.getComputerOrganization(), font));
        document.add(table);
        document.close();
    }

    private static PdfPCell cell(String value, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(Objects.toString(value, ""), font));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(6);
        return cell;
    }
}
