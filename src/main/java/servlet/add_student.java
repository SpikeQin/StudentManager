package servlet;

import util.SecurityUtil;
import dao.StudentD;
import util.LogUtil;
import vo.Teacher;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * 添加学生 Servlet — 教师功能
 *
 * <p>创建学生档案和空成绩记录。随机初始密码只在本次请求的确认页显示。
 * <br>仅教师可操作。
 */
@WebServlet("/add_student")
public class add_student extends HttpServlet {
    private static final Logger LOG = Logger.getLogger(add_student.class.getName());
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("info") instanceof Teacher teacher)) {
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }

        // CSRF Token 校验
        String csrfParam = request.getParameter("csrf_token");
        if (!SecurityUtil.validateCsrfToken(session, csrfParam)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "CSRF 验证失败");
            return;
        }

        String id = Objects.toString(request.getParameter("id"), "").strip();
        String name = Objects.toString(request.getParameter("name"), "").strip();
        String sex = Objects.toString(request.getParameter("sex"), "").strip();
        String major = Objects.toString(request.getParameter("major"), "").strip();
        String schoolDate = Objects.toString(request.getParameter("school_date"), "").strip();
        if (id.isEmpty() || name.isEmpty()) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "学号和姓名不能为空");
            return;
        }

        byte[] random = new byte[9];
        RANDOM.nextBytes(random);
        String initialPassword = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        boolean created;
        try {
            created = new StudentD().insertStudent(id, initialPassword, name, sex, schoolDate, major, "");
        } catch (Exception e) {
            LOG.severe("添加学生失败: " + e.getClass().getSimpleName());
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().print("<script>alert(\"添加失败，学号可能已存在！\");window.location.href='"
                    + request.getContextPath() + "/one_page_student';</script>");
            return;
        }
        if (!created) {
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "未能创建学生档案和成绩记录");
            return;
        }

        LogUtil.log(teacher.getId(), "teacher", "添加学生", "学号:" + id + " 姓名:" + name);
        response.setHeader("Cache-Control", "no-store");
        request.setAttribute("createdStudentId", id);
        request.setAttribute("initialPassword", initialPassword);
        request.getRequestDispatcher("/teacher/main.jsp").forward(request, response);
    }
}
