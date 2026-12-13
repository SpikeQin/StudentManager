package servlet;

import dao.StudentD;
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
import java.util.Objects;

/** 按姓名或学号分页查询学生档案。列表仅属于当前请求，独立标签页互不覆盖。 */
@WebServlet("/one_page_student")
public class one_page_student extends HttpServlet {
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
            StudentD students = new StudentD();
            String key = Objects.toString(request.getParameter("key"), "").strip();
            int total = students.getStudentCount(key);
            ListPage page = ListPage.of(request.getParameter("index"), total);
            request.setAttribute("totalCount", total);
            request.setAttribute("key", key);
            request.setAttribute("listPage", page);
            request.setAttribute("pagePath", ListPage.studentPath(key));
            request.setAttribute("onePageStudent", students.getOnePage(page.index(), ListPage.SIZE, key));
        } catch (SQLException e) {
            throw new ServletException("学生查询失败", e);
        }
        request.getRequestDispatcher("/teacher/main.jsp").forward(request, response);
    }
}
