package servlet;

import dao.CourseD;
import dao.CourseD.Problem;
import dao.OiGrades;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import util.SecurityUtil;

import java.io.IOException;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** 按登录身份展示课程工作区。资源归属和选退课规则由 CourseD 在事务内校验。 */
@WebServlet("/courses")
@MultipartConfig(fileSizeThreshold = OiGrades.MAX_BYTES, maxFileSize = OiGrades.MAX_BYTES,
        maxRequestSize = CourseServlet.MAX_REQUEST)
public class CourseServlet extends HttpServlet {
    static final int MAX_REQUEST = OiGrades.MAX_BYTES + 16384;
    private static final String PREVIEW_KEY = CourseServlet.class.getName() + ".preview";
    private record Pending(String id, Instant expires, CourseD.Preview data) {}

    private static final Map<String, String> NOTICES = Map.of(
            "create", "课程已添加，可以创建教学班了。",
            "section", "教学班已创建，学生现在可以选课。",
            "open", "已开放选课。", "close", "已关闭选退课。",
            "enroll", "已选课。", "drop", "已退课。", "grade", "成绩已保存，学生现在可以查看。",
            "oiImport", "SSOJ 成绩已导入，已有成绩已保留。");
    private final CourseD courses = new CourseD();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("info") == null) {
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }
        try {
            Integer section = request.getParameter("sectionId") == null ? null : number(request, "sectionId");
            String notice = NOTICES.get(Objects.toString(request.getParameter("ok"), ""));
            display(request, response, session, section, notice, null);
        } catch (Problem e) {
            response.sendError(e.status(), e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Object account = session == null ? null : session.getAttribute("info");
        if (request.getContentLengthLong() > MAX_REQUEST) {
            response.sendError(413, "文件不能超过 256 KiB");
            return;
        }
        String submitted;
        try {
            submitted = request.getParameter("csrf_token");
        } catch (IllegalStateException tooLarge) {
            response.sendError(413, "文件不能超过 256 KiB");
            return;
        }
        if (account == null || !SecurityUtil.validateCsrfToken(session, submitted)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "请刷新课程页面后重试");
            return;
        }
        String action = Objects.toString(request.getParameter("action"), "");
        Integer current = null;
        try {
            switch (action) {
                case "create" -> courses.createCourse(account, request.getParameter("name"));
                case "section" -> courses.createSection(account, number(request, "courseId"),
                        request.getParameter("year") + "-" + request.getParameter("season"),
                        request.getParameter("teacherId"), number(request, "capacity"));
                case "open", "close" -> courses.setOpen(account, number(request, "sectionId"), action.equals("open"));
                case "enroll" -> courses.enroll(account, number(request, "sectionId"));
                case "drop" -> courses.drop(account, number(request, "sectionId"));
                case "grade" -> {
                    current = number(request, "sectionId");
                    courses.grade(account, current, request.getParameter("studentId"), number(request, "grade"));
                }
                case "oiPreview" -> {
                    current = number(request, "sectionId");
                    session.removeAttribute(PREVIEW_KEY);
                    var preview = courses.preview(account, current, readGrades(request));
                    request.setAttribute("oiPreview", preview);
                    if (preview.ready()) {
                        Pending pending = new Pending(UUID.randomUUID().toString(), Instant.now().plusSeconds(600), preview);
                        session.setAttribute(PREVIEW_KEY, pending);
                        request.setAttribute("previewId", pending.id());
                    }
                    display(request, response, session, current, null, null);
                    return;
                }
                case "oiImport" -> {
                    current = number(request, "sectionId");
                    courses.importGrades(account, takePreview(session, request.getParameter("previewId"), current));
                }
                default -> throw new Problem(400, "无效的课程操作");
            }
        } catch (Problem e) {
            if (e.status() == 400 || e.status() == 409) {
                response.setStatus(e.status());
                try {
                    display(request, response, session, current, null, e.getMessage());
                } catch (Problem forbidden) {
                    response.sendError(forbidden.status(), forbidden.getMessage());
                }
            } else {
                response.sendError(e.status(), e.getMessage());
            }
            return;
        } catch (SQLException e) {
            throw new ServletException("保存课程信息失败", e);
        }
        response.sendRedirect(request.getContextPath() + "/courses?ok=" + action
                + (current == null ? "" : "&sectionId=" + current + "#roster"));
    }

    private static OiGrades readGrades(HttpServletRequest request) throws IOException {
        try {
            var file = request.getPart("grades");
            if (file == null || file.getSize() == 0) throw new Problem(400, "请选择 SSOJ 导出的成绩文件");
            try (var in = file.getInputStream()) {
                return OiGrades.read(in);
            }
        } catch (ServletException e) {
            throw new Problem(400, "上传格式有误，请重新选择文件");
        } catch (IllegalStateException e) {
            throw new Problem(413, "文件不能超过 256 KiB");
        }
    }

    private static CourseD.Preview takePreview(HttpSession session, String id, int section) {
        synchronized (session) {
            if (!(session.getAttribute(PREVIEW_KEY) instanceof Pending pending)
                    || !pending.id().equals(id) || pending.data().section() != section
                    || !pending.expires().isAfter(Instant.now())) {
                throw new Problem(409, "预览已失效或教学班不一致，请重新上传并核对");
            }
            session.removeAttribute(PREVIEW_KEY);
            return pending.data();
        }
    }

    private void display(HttpServletRequest request, HttpServletResponse response, HttpSession session,
                         Integer section, String notice, String error) throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        try {
            request.setAttribute("coursePage", courses.page(session.getAttribute("info"), section));
        } catch (SQLException e) {
            throw new ServletException("课程查询失败，请确认已执行课程模块的增量建表脚本", e);
        }
        if (session.getAttribute("csrf_token") == null) SecurityUtil.refreshCsrfToken(session);
        request.setAttribute("notice", notice);
        request.setAttribute("error", error);
        request.getRequestDispatcher("/WEB-INF/courses.jsp").forward(request, response);
    }

    private static int number(HttpServletRequest request, String field) {
        try {
            return Integer.parseInt(request.getParameter(field));
        } catch (NumberFormatException e) {
            throw new Problem(400, "请检查必填项并输入有效的整数");
        }
    }
}
