<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="vo.Teacher, util.SecurityUtil, dao.ScoreD, java.util.List, util.ListPage" %>
<%
    Object info = session.getAttribute("info");
    if (!(info instanceof Teacher)) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
    ListPage listPage = (ListPage) request.getAttribute("listPage");
    if (listPage == null) {
        response.sendRedirect(request.getContextPath() + "/one_page_score");
        return;
    }
    List<ScoreD.ScoreWithStudent> scores = (List<ScoreD.ScoreWithStudent>) request.getAttribute("onePageScore");
    boolean singleStudentView = Boolean.TRUE.equals(request.getAttribute("singleStudentView"));
    String[] subjects = {"数据结构", "操作系统", "计算机网络", "计算机组成原理"};
    String[] fields = {"dataStructure", "operatingSystem", "computerNetwork", "computerOrganization"};
    if (session.getAttribute("csrf_token") == null) {
        SecurityUtil.refreshCsrfToken(session);
    }
    String csrf = SecurityUtil.escapeHtml((String) session.getAttribute("csrf_token"));
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <%@ include file="/WEB-INF/head.jspf" %>
    <title>成绩管理 · 蚀山教务管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/staff.css">
    <script defer src="${pageContext.request.contextPath}/resources/js/staff.js"></script>
</head>
<body>
<% request.setAttribute("activeNav", "scores"); %>
<%@ include file="/WEB-INF/header.jspf" %>
<main class="container" id="main">
    <div class="page-head">
        <h1 class="page-title">成绩管理</h1>
        <span class="muted">共 <%=(Integer) request.getAttribute("totalCount")%> 名学生</span>
    </div>
    <div class="panel toolbar staff-tools">
        <form class="staff-search" role="search" action="${pageContext.request.contextPath}/one_page_score" method="get">
            <label for="score-id">学号</label>
            <input id="score-id" type="search" name="id" value="<%=SecurityUtil.escapeHtml(request.getParameter("id"))%>" placeholder="输入完整学号">
            <button class="btn primary" type="submit"><svg class="staff-icon" aria-hidden="true" viewBox="0 0 24 24"><circle cx="10.5" cy="10.5" r="7.5"/><path d="m16 16 5 5"/></svg>查询</button>
            <a class="btn" href="${pageContext.request.contextPath}/one_page_score"><svg class="staff-icon" aria-hidden="true" viewBox="0 0 24 24"><path d="M4 4v6h6M4 10a8.3 8.3 0 1 1 1 6"/></svg><%=singleStudentView ? "查看全部成绩" : "重置"%></a>
        </form>
        <% if (!singleStudentView) { %>
            <a class="btn" href="${pageContext.request.contextPath}/teacher/score_excel.jsp"><svg class="staff-icon" aria-hidden="true" viewBox="0 0 24 24"><path d="M12 3v12m-5-5 5 5 5-5M4 15v5h16v-5"/></svg>导出 Excel</a>
        <% } %>
    </div>
    <div class="panel">
        <div class="table-wrap">
            <table id="table" aria-label="学生成绩">
                <thead>
                    <tr>
                        <th>学号</th><th>姓名</th><th>专业</th>
                        <% for (String subject : subjects) { %><th><%=subject%></th><% } %>
                        <th class="staff-operation">操作</th>
                    </tr>
                </thead>
                <tbody>
                <% if (scores.isEmpty()) { %>
                    <tr><td colspan="8" class="empty"><%=singleStudentView ? "未找到该学号的成绩记录" : "暂无成绩记录"%></td></tr>
                <% }
                    int row = 0;
                    for (ScoreD.ScoreWithStudent score : scores) {
                        String formId = "score-" + (++row);
                        String id = SecurityUtil.escapeHtml(score.getId());
                        String[] values = {score.getDataStructure(), score.getOperatingSystem(),
                                score.getComputerNetwork(), score.getComputerOrganization()};
                %>
                    <tr>
                        <td class="mono"><%=id%></td>
                        <td><%=SecurityUtil.escapeHtml(score.getStudentName())%></td>
                        <td><%=SecurityUtil.escapeHtml(score.getStudentMajor())%></td>
                        <% for (int col = 0; col < fields.length; col++) {
                            String grade = SecurityUtil.escapeHtml(values[col]);
                        %>
                            <td>
                                <span class="mono" data-preview><%=grade.isBlank() ? "—" : grade%></span>
                                <input data-editor hidden form="<%=formId%>" name="<%=fields[col]%>" aria-label="<%=subjects[col]%>"
                                       type="number" min="0" max="100" step="1" inputmode="numeric" value="<%=grade%>">
                            </td>
                        <% } %>
                        <td>
                            <form id="<%=formId%>" class="actions staff-actions" method="post" action="${pageContext.request.contextPath}/update_score" data-row-form>
                                <input type="hidden" name="csrf_token" value="<%=csrf%>">
                                <input type="hidden" name="index" value="<%=listPage.index()%>">
                                <input type="hidden" name="single" value="<%=singleStudentView%>">
                                <input type="hidden" name="stuno" value="<%=id%>">
                                <button type="button" class="link" data-preview data-edit>编辑</button>
                                <button type="submit" class="link" data-editor hidden>保存</button>
                                <button type="button" class="link" data-editor data-cancel hidden>取消</button>
                            </form>
                        </td>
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
