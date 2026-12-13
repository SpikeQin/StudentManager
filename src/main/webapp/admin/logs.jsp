<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="vo.Teacher, util.SecurityUtil, vo.OperationLog, java.util.List, util.ListPage" %>
<%
    Object info = session.getAttribute("info");
    if (!(info instanceof Teacher) || !"admin".equals(((Teacher) info).getRole())) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
    List<OperationLog> logs = (List<OperationLog>) request.getAttribute("logList");
    ListPage listPage = (ListPage) request.getAttribute("listPage");
    if (logs == null || listPage == null) {
        response.sendRedirect(request.getContextPath() + "/admin_dashboard?tab=logs");
        return;
    }
    response.setHeader("Cache-Control", "no-store");
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <%@ include file="/WEB-INF/head.jspf" %>
    <title>操作日志 · 蚀山教务管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/staff.css">
</head>
<body>
<% request.setAttribute("activeNav", "logs"); %>
<%@ include file="/WEB-INF/header.jspf" %>
<main class="container" id="main">
    <div class="page-head">
        <h1 class="page-title">操作日志</h1>
        <span class="muted">共 <%=(Integer) request.getAttribute("totalCount")%> 条记录</span>
    </div>
    <div class="panel">
        <div class="table-wrap">
            <table id="table" aria-label="操作日志">
                <thead>
                    <tr><th>ID</th><th>用户</th><th>类型</th><th>操作</th><th>详情</th><th>时间</th></tr>
                </thead>
                <tbody>
                <% if (logs.isEmpty()) { %>
                    <tr><td class="empty" colspan="6">暂无操作日志</td></tr>
                <% }
                    for (OperationLog log : logs) {
                        String role = log.getUserType();
                        String type = "admin".equals(role) ? "管理员" : "teacher".equals(role) ? "教师"
                                : "student".equals(role) ? "学生" : SecurityUtil.escapeHtml(role);
                        String detail = SecurityUtil.escapeHtml(log.getDetail());
                        String created = log.getCreatedAt();
                %>
                    <tr>
                        <td class="mono muted"><%=log.getId()%></td>
                        <td class="mono"><%=SecurityUtil.escapeHtml(log.getUserId())%></td>
                        <td><%=type%></td>
                        <td><%=SecurityUtil.escapeHtml(log.getAction())%></td>
                        <td class="staff-log-detail"><%=detail.isBlank() ? "—" : detail%></td>
                        <td class="mono muted"><%=created == null ? "—" : SecurityUtil.escapeHtml(created.substring(0, Math.min(19, created.length())))%></td>
                    </tr>
                <% } %>
                </tbody>
            </table>
        </div>
        <%@ include file="/WEB-INF/teacher-pagination.jspf" %>
    </div>
</main>
</body>
</html>
