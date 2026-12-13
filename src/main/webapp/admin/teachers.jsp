<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="vo.Teacher, util.SecurityUtil, java.util.List, jakarta.servlet.DispatcherType" %>
<%
    Object info = session.getAttribute("info");
    if (!(info instanceof Teacher) || !"admin".equals(((Teacher) info).getRole())) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
    if (request.getDispatcherType() == DispatcherType.REQUEST) {
        response.sendRedirect(request.getContextPath() + "/admin_dashboard?tab=teachers");
        return;
    }
    response.setHeader("Cache-Control", "no-store");
    List<Teacher> teachers = (List<Teacher>) request.getAttribute("teachers");
    if (session.getAttribute("csrf_token") == null) {
        SecurityUtil.refreshCsrfToken(session);
    }
    String csrf = SecurityUtil.escapeHtml((String) session.getAttribute("csrf_token"));
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <%@ include file="/WEB-INF/head.jspf" %>
    <title>教师管理 · 蚀山教务管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/staff.css">
    <script defer src="${pageContext.request.contextPath}/resources/js/staff.js"></script>
</head>
<body>
<% request.setAttribute("activeNav", "teachers"); %>
<%@ include file="/WEB-INF/header.jspf" %>
<main class="container" id="main">
    <div class="page-head">
        <h1 class="page-title">教师管理</h1>
        <div class="actions">
            <% if (teachers != null) { %>
                <span class="muted">共 <%=teachers.size()%> 人</span>
            <% } %>
            <button type="button" class="btn primary" data-open-dialog="addDialog"><svg class="staff-icon" aria-hidden="true" viewBox="0 0 24 24"><path d="M5 12h14M12 5v14"/></svg>添加教师</button>
        </div>
    </div>
    <% if (teachers == null) { %>
        <div class="notice error" role="alert">
            教师列表加载失败。<a class="link" href="${pageContext.request.contextPath}/admin_dashboard?tab=teachers">重新加载</a>
        </div>
    <% } else { %>
    <div class="panel">
        <div class="table-wrap">
            <table id="table" aria-label="教师账号">
                <thead>
                    <tr><th>教师号</th><th>姓名</th><th>性别</th><th>邮箱</th><th>角色</th><th class="staff-operation">操作</th></tr>
                </thead>
                <tbody>
                <% if (teachers.isEmpty()) { %>
                    <tr><td class="empty" colspan="6">暂无教师数据</td></tr>
                <% }
                    int row = 0;
                    for (Teacher teacher : teachers) {
                        String formId = "teacher-" + (++row);
                        String id = SecurityUtil.escapeHtml(teacher.getId());
                        String name = SecurityUtil.escapeHtml(teacher.getName());
                        String sex = SecurityUtil.escapeHtml(teacher.getSex());
                        String email = SecurityUtil.escapeHtml(teacher.getEmail());
                        boolean isAdmin = "admin".equals(teacher.getRole());
                %>
                    <tr>
                        <td class="mono"><%=id%></td>
                        <td>
                            <span data-preview><%=name.isBlank() ? "—" : name%></span>
                            <input data-editor hidden form="<%=formId%>" name="name" aria-label="姓名" value="<%=name%>" maxlength="50">
                        </td>
                        <td>
                            <span data-preview><%=sex.isBlank() ? "—" : sex%></span>
                            <input data-editor hidden form="<%=formId%>" name="sex" aria-label="性别" value="<%=sex%>" maxlength="50">
                        </td>
                        <td>
                            <span data-preview><%=email.isBlank() ? "—" : email%></span>
                            <input data-editor hidden form="<%=formId%>" type="email" name="email" aria-label="邮箱" value="<%=email%>" maxlength="50">
                        </td>
                        <td><span class="status <%=isAdmin ? "success" : "idle"%>"><%=isAdmin ? "管理员" : "教师"%></span></td>
                        <td>
                            <div class="actions staff-actions">
                                <form id="<%=formId%>" class="actions" method="post" action="${pageContext.request.contextPath}/admin_dashboard" data-row-form>
                                    <input type="hidden" name="csrf_token" value="<%=csrf%>">
                                    <input type="hidden" name="action" value="editTeacher">
                                    <input type="hidden" name="id" value="<%=id%>">
                                    <button type="button" class="link" data-preview data-edit>编辑</button>
                                    <button type="submit" class="link" data-editor hidden>保存</button>
                                    <button type="button" class="link" data-editor data-cancel hidden>取消</button>
                                </form>
                                <form data-preview method="post" action="${pageContext.request.contextPath}/admin_dashboard"
                                      data-confirm="确定删除教师 <%=name%>（<%=id%>）吗？此操作无法撤销。">
                                    <input type="hidden" name="csrf_token" value="<%=csrf%>">
                                    <input type="hidden" name="action" value="deleteTeacher">
                                    <input type="hidden" name="id" value="<%=id%>">
                                    <button type="submit" class="link danger">删除</button>
                                </form>
                            </div>
                        </td>
                    </tr>
                <% } %>
                </tbody>
            </table>
        </div>
    </div>
    <% } %>
    <dialog id="addDialog" aria-labelledby="add-title">
        <form action="${pageContext.request.contextPath}/admin_dashboard" method="post">
            <input type="hidden" name="csrf_token" value="<%=csrf%>">
            <input type="hidden" name="action" value="addTeacher">
            <div class="dialog-head">
                <h2 id="add-title">添加教师</h2>
                <button class="link" type="button" data-close-dialog aria-label="关闭">×</button>
            </div>
            <div class="dialog-body">
                <div class="field">
                    <label for="teacher-id">教师号</label>
                    <input id="teacher-id" name="id" maxlength="50" autocomplete="off" required autofocus>
                </div>
                <div class="field">
                    <label for="teacher-password">初始密码</label>
                    <input id="teacher-password" type="password" name="password" autocomplete="new-password" required>
                </div>
                <div class="field">
                    <label for="teacher-name">姓名</label>
                    <input id="teacher-name" name="name" maxlength="50" placeholder="选填">
                </div>
                <div class="field">
                    <label for="teacher-sex">性别</label>
                    <input id="teacher-sex" name="sex" maxlength="50" placeholder="选填">
                </div>
                <div class="field">
                    <label for="teacher-email">邮箱</label>
                    <input id="teacher-email" type="email" name="email" maxlength="50" placeholder="选填">
                </div>
            </div>
            <div class="dialog-foot">
                <button type="button" class="btn" data-close-dialog>取消</button>
                <button type="submit" class="btn primary">添加</button>
            </div>
        </form>
    </dialog>
</main>
</body>
</html>
