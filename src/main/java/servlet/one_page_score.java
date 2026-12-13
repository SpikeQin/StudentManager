package servlet;

import dao.ScoreD;
import dao.ScoreD.ScoreWithStudent;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import util.ListPage;
import vo.Teacher;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

/** 按学号查询个人成绩或分页查看全部成绩。列表仅属于当前请求，独立标签页互不覆盖。 */
@WebServlet("/one_page_score")
public class one_page_score extends HttpServlet {
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("info") instanceof Teacher)) {
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }
        response.setHeader("Cache-Control", "no-store");
        try {
            ScoreD scores = new ScoreD();
            String id = request.getParameter("id");
            if (id == null || id.isBlank()) {
                int total = scores.getScoreCount();
                ListPage page = ListPage.of(request.getParameter("index"), total);
                request.setAttribute("totalCount", total);
                request.setAttribute("listPage", page);
                request.setAttribute("onePageScore", scores.getOnePageWithStudent(page.index(), ListPage.SIZE));
            } else {
                ScoreWithStudent score = scores.findWithIdWithStudent(id);
                request.setAttribute("totalCount", score == null ? 0 : 1);
                request.setAttribute("singleStudentView", true);
                request.setAttribute("listPage", new ListPage(1, 1));
                request.setAttribute("onePageScore", score == null ? List.of() : List.of(score));
            }
            request.setAttribute("pagePath", ListPage.scorePath(id));
        } catch (SQLException e) {
            throw new ServletException("成绩查询失败", e);
        }
        request.getRequestDispatcher("/teacher/score.jsp").forward(request, response);
    }
}
