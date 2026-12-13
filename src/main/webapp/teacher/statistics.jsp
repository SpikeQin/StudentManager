<%--
  成绩统计看板 — 教师 / 管理员

  分布条和人数展示四科统计指标（最高/最低/平均分、及格率、优秀率、五段分布）。
--%>
<%@ page import="vo.Teacher, servlet.score_statistics.SubjectStat, java.util.List" %>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%-- 身份校验：未登录或非教师角色重定向到登录页；若无统计数据则请求数据 --%>
<%
    Object info = session.getAttribute("info");
    if (!(info instanceof Teacher)) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
    List<SubjectStat> statList = (List<SubjectStat>) request.getAttribute("statList");
    Integer totalStudents = (Integer) request.getAttribute("totalStudents");
    if (statList == null) {
        response.sendRedirect(request.getContextPath() + "/score_statistics");
        return;
    }
    response.setHeader("Cache-Control", "no-store");
    long valid = 0, passed = 0, excellent = 0;
    for (SubjectStat subject : statList) {
        valid += subject.count;
        passed += subject.passCount;
        excellent += subject.excellentCount;
    }
    String[] bands = {"0–59", "60–69", "70–79", "80–89", "90–100"};
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <%@ include file="/WEB-INF/head.jspf" %>
    <title>统计看板 · 蚀山教务管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/statistics.css">
</head>
<body>
<% request.setAttribute("activeNav", "statistics"); %>
<%@ include file="/WEB-INF/header.jspf" %>
<main class="container" id="main">
    <div class="page-head">
        <h1 class="page-title">统计看板</h1>
        <a class="btn" href="${pageContext.request.contextPath}/teacher/score_excel.jsp">
            <svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.8">
                <path d="M12 3v12m-5-5 5 5 5-5M4 16v4h16v-4"/>
            </svg>
            导出 Excel
        </a>
    </div>
    <dl class="stat-grid">
        <div class="panel stat"><dt>学生总数</dt><dd class="mono"><%=totalStudents == null ? 0 : totalStudents%></dd></div>
        <div class="panel stat"><dt>有效成绩条数</dt><dd class="mono"><%=valid%></dd></div>
        <div class="panel stat"><dt>整体及格率</dt><dd class="mono"><%=valid == 0 ? "—" : Math.round(passed * 100.0 / valid) + "%"%></dd></div>
        <div class="panel stat"><dt>整体优秀率</dt><dd class="mono"><%=valid == 0 ? "—" : Math.round(excellent * 100.0 / valid) + "%"%></dd></div>
    </dl>
    <section class="panel stat-block" aria-labelledby="summary">
        <div class="toolbar">
            <h2 id="summary">各科成绩</h2>
            <span class="muted">按有效成绩统计，60 分及格，90 分优秀</span>
        </div>
        <div class="table-wrap">
            <table>
                <thead><tr>
                    <th>科目</th><th>参考人数</th><th>平均分</th><th>最高分</th><th>最低分</th><th>及格率</th><th>优秀率</th>
                </tr></thead>
                <tbody>
                <% for (SubjectStat s : statList) { %>
                    <tr>
                        <td><%=util.SecurityUtil.escapeHtml(s.name)%></td>
                        <td class="mono"><%=s.count%></td>
                        <% if (s.count == 0) { %>
                            <td class="muted" colspan="5">暂无有效成绩</td>
                        <% } else { %>
                            <td class="mono"><strong><%=s.average()%></strong></td>
                            <td class="mono"><%=s.max%></td>
                            <td class="mono"><%=s.min%></td>
                            <td class="mono"><%=Math.round(s.passCount * 100.0 / s.count)%>%</td>
                            <td class="mono"><%=Math.round(s.excellentCount * 100.0 / s.count)%>%</td>
                        <% } %>
                    </tr>
                <% } %>
                </tbody>
            </table>
        </div>
    </section>
    <section class="panel stat-block" aria-labelledby="distribution">
        <div class="toolbar">
            <h2 id="distribution">分数段分布</h2>
            <span class="muted">条形长度表示本科目各分数段人数占比</span>
        </div>
        <div class="distributions">
        <% for (SubjectStat s : statList) { %>
            <section>
                <h3><%=util.SecurityUtil.escapeHtml(s.name)%></h3>
                <% if (s.count == 0) { %>
                    <p class="empty">暂无有效成绩</p>
                <% } else { %>
                    <% for (int i = 0; i < bands.length; i++) { %>
                        <div class="band">
                            <span class="mono muted"><%=bands[i]%></span>
                            <span class="track" aria-hidden="true"><span style="width: <%=s.distribution[i] * 100.0 / s.count%>%"></span></span>
                            <span class="band-total"><%=s.distribution[i]%> 人</span>
                        </div>
                    <% } %>
                <% } %>
            </section>
        <% } %>
        </div>
    </section>
</main>
</body>
</html>
