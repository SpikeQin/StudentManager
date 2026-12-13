package servlet;

import dao.StudentD;
import util.ListPage;
import util.LogUtil;
import util.SecurityUtil;
import vo.Teacher;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.logging.Logger;

/**
 * 删除学生 Servlet — 教师功能
 *
 * <p>删除学生及其成绩记录（级联删除），仅处理 POST。
 * <br>仅教师可操作。
 */
@WebServlet("/delete_student")
public class delete_student extends HttpServlet {
    private static final Logger LOG = Logger.getLogger(delete_student.class.getName());

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("info") instanceof Teacher teacher)) {
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }

        if (!SecurityUtil.validateCsrfToken(session, request.getParameter("csrf_token"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "CSRF 验证失败");
            return;
        }

        String id = request.getParameter("id");
        if (id == null || id.isBlank()) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "学号不能为空");
            return;
        }

        boolean deleted;
        try {
            deleted = new StudentD().deleteStudent(id);
        } catch (Exception e) {
            LOG.severe("删除学生失败: " + e.getMessage());
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "删除失败，请稍后重试");
            return;
        }
        if (!deleted) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "学生不存在或已被删除");
            return;
        }
        LogUtil.log(teacher.getId(), "teacher", "删除学生", "学号:" + id);
        response.sendRedirect(request.getContextPath() + ListPage.returnTo(
                ListPage.studentPath(request.getParameter("key")), request.getParameter("index")));
    }
}
