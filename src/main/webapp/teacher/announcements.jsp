<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="vo.Teacher, util.SecurityUtil, vo.Announcement, dao.AnnouncementD, java.util.List" %>
<%
    Object info = session.getAttribute("info");
    if (!(info instanceof Teacher)) {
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
    if (session.getAttribute("csrf_token") == null) {
        SecurityUtil.refreshCsrfToken(session);
    }
    String csrf = SecurityUtil.escapeHtml((String) session.getAttribute("csrf_token"));
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <%@ include file="/WEB-INF/head.jspf" %>
    <title>公告管理 · 蚀山教务管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/staff.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/personal.css">
</head>
<body>
<% request.setAttribute("activeNav", "announcements"); %>
<%@ include file="/WEB-INF/header.jspf" %>
<main class="container" id="main">
    <div class="page-head">
        <h1 class="page-title">公告管理</h1>
        <div class="actions">
            <% if (announcements != null) { %>
                <span class="muted">共 <%=announcements.size()%> 条</span>
            <% } %>
            <button type="button" class="btn primary" data-open-dialog="addDialog"><svg class="staff-icon" aria-hidden="true" viewBox="0 0 24 24"><path d="M5 12h14M12 5v14"/></svg>发布公告</button>
        </div>
    </div>
    <% if (announcements == null) { %>
        <div class="notice error" role="alert">
            公告加载失败。<a class="link" href="${pageContext.request.contextPath}/teacher/announcements.jsp">重新加载</a>
        </div>
    <% } else if (announcements.isEmpty()) { %>
        <div class="panel empty">暂无公告</div>
    <% } else { %>
        <div class="personal-stack">
            <% for (Announcement item : announcements) {
                String created = item.getCreatedAt();
                String title = SecurityUtil.escapeHtml(item.getTitle());
            %>
                <article class="panel personal-block bulletin">
                    <header>
                        <h2><%=title%></h2>
                        <div class="actions">
                            <% if (created != null) { %>
                                <span class="mono muted"><%=SecurityUtil.escapeHtml(created.substring(0, Math.min(16, created.length())))%></span>
                            <% } %>
                            <form method="post" action="${pageContext.request.contextPath}/announcement_manage" data-confirm="确定删除公告《<%=title%>》吗？">
                                <input type="hidden" name="csrf_token" value="<%=csrf%>">
                                <input type="hidden" name="action" value="delete">
                                <input type="hidden" name="id" value="<%=item.getId()%>">
                                <button class="link danger" type="submit">删除</button>
                            </form>
                        </div>
                    </header>
                    <div class="muted"><%=SecurityUtil.escapeHtml(item.getPublisher())%> 发布</div>
                    <p><%=SecurityUtil.escapeHtml(item.getContent())%></p>
                </article>
            <% } %>
        </div>
    <% } %>
    <dialog id="addDialog" aria-labelledby="add-title">
        <form action="${pageContext.request.contextPath}/announcement_manage" method="post">
            <input type="hidden" name="csrf_token" value="<%=csrf%>">
            <input type="hidden" name="action" value="add">
            <div class="dialog-head">
                <h2 id="add-title">发布公告</h2>
                <button type="button" class="link" data-close-dialog aria-label="关闭">×</button>
            </div>
            <div class="dialog-body">
                <div class="field">
                    <label for="announcement-title">标题</label>
                    <input id="announcement-title" name="title" maxlength="200" placeholder="输入公告标题" required autofocus>
                </div>
                <div class="field">
                    <label for="announcement-content">内容</label>
                    <textarea id="announcement-content" name="content" rows="7" placeholder="输入公告正文" required></textarea>
                </div>
            </div>
            <div class="dialog-foot">
                <button type="button" class="btn" data-close-dialog>取消</button>
                <button type="submit" class="btn primary">发布</button>
            </div>
        </form>
    </dialog>
</main>
</body>
</html>
