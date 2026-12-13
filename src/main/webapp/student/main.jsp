<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="vo.Student, dao.ScoreD, util.SecurityUtil" %>
<%!
    // 与教师统计口径一致，缺考、空白等旧数据保留原文，不按零分计入平均分。
    private static Integer numericScore(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            int value = Integer.parseInt(raw.trim());
            return value >= 0 && value <= 100 ? value : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
%>
<%
    Object info = session.getAttribute("info");
    if (!(info instanceof Student)) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
    response.setHeader("Cache-Control", "no-store");
    ScoreD.ScoreWithStudent result = null;
    boolean loadFailed = false;
    try {
        result = new ScoreD().findWithIdWithStudent(((Student) info).getId());
    } catch (Exception e) {
        application.log("成绩查询失败", e);
        loadFailed = true;
    }
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <%@ include file="/WEB-INF/head.jspf" %>
    <title>我的成绩 · 蚀山教务管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/personal.css">
</head>
<body>
<% request.setAttribute("activeNav", "results"); %>
<%@ include file="/WEB-INF/header.jspf" %>
<main class="container" id="main">
    <div class="page-head">
        <h1 class="page-title">我的成绩</h1>
        <% if (result != null) { %>
            <a class="btn primary" href="pdf.jsp" aria-label="下载个人成绩单 PDF">
                <svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                     stroke-linecap="round" stroke-linejoin="round" stroke-width="1.8">
                    <path d="M12 3v12m-5-5 5 5 5-5M4 16v4h16v-4"/>
                </svg>
                下载成绩单 PDF
            </a>
        <% } %>
    </div>
    <% if (loadFailed) { %>
        <div class="notice error" role="alert">
            成绩查询失败。<a class="link" href="main.jsp">重新加载</a>
        </div>
    <% } else if (result == null) { %>
        <div class="panel empty">暂无成绩记录</div>
    <% } else {
        String[] subjects = {"数据结构", "操作系统", "计算机网络", "计算机组成原理"};
        String[] scores = {result.getDataStructure(), result.getOperatingSystem(),
                           result.getComputerNetwork(), result.getComputerOrganization()};
        int count = 0, sum = 0, passed = 0;
    %>
        <div class="personal-grid">
            <section class="panel results" aria-labelledby="subjects">
                <header class="personal-heading">
                    <h2 id="subjects">四科成绩</h2>
                    <a class="link" href="${pageContext.request.contextPath}/courses">查看学期课程成绩 →</a>
                </header>
                <div class="table-wrap">
                    <table aria-labelledby="subjects">
                        <thead>
                        <tr>
                            <th scope="col">科目</th>
                            <th scope="col">成绩<span class="full-mark">（满分 100）</span></th>
                            <th scope="col">状态</th>
                        </tr>
                        </thead>
                        <tbody>
                        <% for (int i = 0; i < subjects.length; i++) {
                            String raw = scores[i];
                            boolean blank = raw == null || raw.isBlank();
                            Integer mark = numericScore(raw);
                            if (mark != null) {
                                count++;
                                sum += mark;
                                if (mark >= 60) passed++;
                            }
                        %>
                            <tr>
                                <td><%=subjects[i]%></td>
                                <td>
                                    <div class="mark">
                                        <span class="mono"><%=blank ? "—" : SecurityUtil.escapeHtml(raw)%></span>
                                        <% if (mark != null) { %>
                                            <span class="mark-track" aria-hidden="true">
                                                <span style="width: <%=mark%>%"></span>
                                            </span>
                                        <% } %>
                                    </div>
                                </td>
                                <td>
                                    <% if (mark == null) { %>
                                        <span class="status idle"><%=blank ? "未录入" : "未计入"%></span>
                                    <% } else if (mark >= 60) { %>
                                        <span class="status success">及格</span>
                                    <% } else { %>
                                        <span class="status error">不及格</span>
                                    <% } %>
                                </td>
                            </tr>
                        <% } %>
                        </tbody>
                    </table>
                </div>
            </section>
            <aside class="personal-stack">
                <section class="panel personal-block">
                    <h2>成绩概览</h2>
                    <dl class="result-stats">
                        <div><dt>已计分科目</dt><dd class="mono"><%=count%> / <%=subjects.length%></dd></div>
                        <div><dt>平均分</dt><dd class="mono"><%=count == 0 ? "—" : Math.round(sum * 10.0 / count) / 10.0%></dd></div>
                        <div><dt>及格科目</dt><dd class="mono"><%=count == 0 ? "—" : passed%></dd></div>
                    </dl>
                </section>
                <section class="panel personal-block">
                    <h2>学籍信息</h2>
                    <dl class="personal-details">
                        <dt>学号</dt><dd class="mono"><%=SecurityUtil.escapeHtml(result.getId())%></dd>
                        <dt>姓名</dt><dd><%=SecurityUtil.escapeHtml(result.getStudentName())%></dd>
                        <dt>专业</dt><dd><%=SecurityUtil.escapeHtml(result.getStudentMajor())%></dd>
                    </dl>
                </section>
            </aside>
        </div>
    <% } %>
</main>
</body>
</html>
