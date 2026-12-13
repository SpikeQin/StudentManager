package servlet;

import dao.ScoreD;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import vo.Teacher;

import java.io.IOException;
import java.sql.SQLException;

/** 保留原下载地址。数据库按行读取，工作簿将窗口之外的行写入压缩临时文件。 */
@WebServlet("/teacher/score_excel.jsp")
public class ScoreExportServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("info") instanceof Teacher)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "需要教师权限");
            return;
        }

        try (SXSSFWorkbook workbook = new SXSSFWorkbook(100)) {
            workbook.setCompressTempFiles(true);
            ScoreSheet writer = new ScoreSheet(workbook);
            new ScoreD().forEachWithStudent(writer::append);
            writer.finish();
            // 查询完成后已归还连接。网络传输不会占用数据库连接。
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment; filename=scores.xlsx");
            workbook.write(response.getOutputStream());
        } catch (SQLException e) {
            throw new ServletException("成绩导出失败", e);
        }
    }

    private static final class ScoreSheet {
        private static final String[] LABELS = {
                "学号", "姓名", "专业", "数据结构", "操作系统", "计算机网络", "计算机组成原理"
        };
        private static final int[] WIDTHS = {22, 18, 28, 15, 15, 17, 21};
        private final SXSSFWorkbook workbook;
        private final CellStyle heading;
        private Sheet sheet;
        private int nextRow;

        ScoreSheet(SXSSFWorkbook workbook) {
            this.workbook = workbook;
            Font font = workbook.createFont();
            font.setColor(IndexedColors.WHITE.getIndex());
            font.setBold(true);
            heading = workbook.createCellStyle();
            heading.setFont(font);
            heading.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            heading.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            heading.setVerticalAlignment(VerticalAlignment.CENTER);
            startSheet();
        }

        private void startSheet() {
            sheet = workbook.createSheet("学生成绩" + (workbook.getNumberOfSheets() + 1));
            sheet.createFreezePane(1, 1);
            Row header = sheet.createRow(0);
            header.setHeightInPoints(24);
            for (int i = 0; i < LABELS.length; i++) {
                sheet.setColumnWidth(i, WIDTHS[i] * 256);
                Cell cell = header.createCell(i);
                cell.setCellStyle(heading);
                cell.setCellValue(LABELS[i]);
            }
            nextRow = 1;
        }

        void append(ScoreD.ScoreWithStudent record) {
            if (nextRow == SpreadsheetVersion.EXCEL2007.getMaxRows()) {
                finish();
                startSheet();
            }
            Row row = sheet.createRow(nextRow++);
            // 文本直接写字符串单元格，保留前导零和等号开头的原文。
            row.createCell(0).setCellValue(record.getId());
            row.createCell(1).setCellValue(record.getStudentName());
            row.createCell(2).setCellValue(record.getStudentMajor());
            grade(row.createCell(3), record.getDataStructure());
            grade(row.createCell(4), record.getOperatingSystem());
            grade(row.createCell(5), record.getComputerNetwork());
            grade(row.createCell(6), record.getComputerOrganization());
        }

        private static void grade(Cell cell, String value) {
            if (value == null || value.isBlank()) return;
            try {
                int score = Integer.parseInt(value.trim());
                if (score >= 0 && score <= 100) {
                    cell.setCellValue(score);
                    return;
                }
            } catch (NumberFormatException ignored) {
                // 旧数据中的非整数按原文保留，供教师核对。
            }
            cell.setCellValue(value);
        }

        void finish() {
            sheet.setAutoFilter(new CellRangeAddress(0, nextRow - 1, 0, LABELS.length - 1));
        }
    }
}
