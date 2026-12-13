<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="vo.Student, vo.Announcement, dao.AnnouncementD, java.util.List, util.SecurityUtil" %>
<%
    if (!(session.getAttribute("info") instanceof Student)) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
    response.setHeader("Cache-Control", "no-store");
    List<Announcement> announcements = null;
    try {
        announcements = new AnnouncementD().getAll();
    } catch (Exception e) {
        application.log("公告查询失败", e);
    }
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <%@ include file="/WEB-INF/head.jspf" %>
    <title>教学公告 · 蚀山教务管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/personal.css">
</head>
<body>
<% request.setAttribute("activeNav", "announcements"); %>
<%@ include file="/WEB-INF/header.jspf" %>
<main class="container" id="main">
    <div class="page-head">
        <h1 class="page-title">教学公告</h1>
        <% if (announcements != null) { %>
            <span class="muted">共 <%=announcements.size()%> 条</span>
        <% } %>
    </div>
    <% if (announcements == null) { %>
        <div class="notice error" role="alert">
            公告加载失败。<a class="link" href="announcements.jsp">重新加载</a>
        </div>
    <% } else if (announcements.isEmpty()) { %>
        <div class="panel empty">暂无公告</div>
    <% } else { %>
        <div class="personal-stack">
            <% for (Announcement item : announcements) {
                String created = item.getCreatedAt();
            %>
                <article class="panel personal-block bulletin">
                    <header>
                        <h2><%=SecurityUtil.escapeHtml(item.getTitle())%></h2>
                        <% if (created != null) { %>
                            <span class="mono muted"><%=SecurityUtil.escapeHtml(created.substring(0, Math.min(16, created.length())))%></span>
                        <% } %>
                    </header>
                    <div class="muted"><%=SecurityUtil.escapeHtml(item.getPublisher())%> 发布</div>
                    <p><%=SecurityUtil.escapeHtml(item.getContent())%></p>
                </article>
            <% } %>
        </div>
    <% } %>
</main>
</body>
</html>
