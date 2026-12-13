package servlet;

import dao.StudentD;
import dao.ScoreD;
import vo.Teacher;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** 教师和管理员的四科成绩统计。 */
@WebServlet("/score_statistics")
public class score_statistics extends HttpServlet {
    private static final Logger LOG = Logger.getLogger(score_statistics.class.getName());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        HttpSession session = req.getSession();
        Object info = session.getAttribute("info");
        if (!(info instanceof Teacher)) {
            resp.sendRedirect(req.getContextPath() + "/login.jsp");
            return;
        }

        try {
            SubjectStat data = new SubjectStat("数据结构");
            SubjectStat os = new SubjectStat("操作系统");
            SubjectStat network = new SubjectStat("计算机网络");
            SubjectStat organization = new SubjectStat("计算机组成原理");
            new ScoreD().forEachScore(score -> {
                data.add(score.getDataStructure());
                os.add(score.getOperatingSystem());
                network.add(score.getComputerNetwork());
                organization.add(score.getComputerOrganization());
            });

            req.setAttribute("statList", List.of(data, os, network, organization));
            req.setAttribute("totalStudents", new StudentD().getStudentCount());
            req.getRequestDispatcher("/teacher/statistics.jsp").forward(req, resp);
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "成绩统计失败", e);
            throw new ServletException("成绩统计失败", e);
        }
    }

    /**
     * 单科成绩统计数据结构
     */
    public static class SubjectStat {
        public final String name;
        private long sum;
        public int count, max = Integer.MIN_VALUE, min = Integer.MAX_VALUE;
        public int passCount, excellentCount;
        /** 分数段分布：[0]=&lt;60, [1]=60-69, [2]=70-79, [3]=80-89, [4]=90-100 */
        public final int[] distribution = new int[5];

        public SubjectStat(String name) { this.name = name; }

        void add(String value) {
            if (value == null || value.isBlank()) return;
            int v;
            try {
                v = Integer.parseInt(value.trim());
            } catch (NumberFormatException ignored) {
                return;
            }
            if (v < 0 || v > 100) return;
            count++; sum += v;
            if (v > max) max = v;
            if (v < min) min = v;
            if (v >= 60) passCount++;
            if (v >= 90) excellentCount++;
            if (v < 60) distribution[0]++;
            else if (v < 70) distribution[1]++;
            else if (v < 80) distribution[2]++;
            else if (v < 90) distribution[3]++;
            else distribution[4]++;
        }

        public double average() {
            return count == 0 ? 0 : Math.round((double) sum / count * 10.0) / 10.0;
        }
    }
}
