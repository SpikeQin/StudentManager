<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="vo.Teacher, util.SecurityUtil, vo.Student, java.util.List, util.ListPage" %>
<%
    Object info = session.getAttribute("info");
    if (!(info instanceof Teacher)) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
    String initialPassword = (String) request.getAttribute("initialPassword");
    ListPage listPage = (ListPage) request.getAttribute("listPage");
    if (initialPassword == null && listPage == null) {
        response.sendRedirect(request.getContextPath() + "/one_page_student");
        return;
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
    <title>学生管理 · 蚀山教务管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/staff.css">
    <script defer src="${pageContext.request.contextPath}/resources/js/staff.js"></script>
</head>
<body>
<% request.setAttribute("activeNav", "students"); %>
<%@ include file="/WEB-INF/header.jspf" %>
<main class="container" id="main">
    <%-- 只在建档成功的当前请求展示密码，离开页面时清除。 --%>
    <% if (initialPassword != null) { %>
    <section class="panel staff-receipt">
        <h1 class="page-title">学生档案已创建</h1>
        <dl>
            <dt>学号</dt>
            <dd class="mono"><%=SecurityUtil.escapeHtml((String) request.getAttribute("createdStudentId"))%></dd>
            <dt>初始密码</dt>
            <dd><code id="initial-password"><%=SecurityUtil.escapeHtml(initialPassword)%></code></dd>
        </dl>
        <p class="notice">初始密码仅显示一次，请单独告知学生，并提醒其登录后修改密码。</p>
        <a class="btn primary" href="${pageContext.request.contextPath}/one_page_student">返回学生管理</a>
    </section>
    <%
        } else {
            List<Student> students = (List<Student>) request.getAttribute("onePageStudent");
            String key = SecurityUtil.escapeHtml((String) request.getAttribute("key"));
    %>
    <div class="page-head">
        <h1 class="page-title">学生管理</h1>
        <span class="muted">共 <%=(Integer) request.getAttribute("totalCount")%> 名学生</span>
    </div>
    <div class="panel toolbar staff-tools">
        <form class="staff-search" role="search" action="${pageContext.request.contextPath}/one_page_student" method="get">
            <label for="find-text">关键词</label>
            <input id="find-text" type="search" name="key" value="<%=key%>" placeholder="学号或姓名">
            <button class="btn primary" type="submit"><svg class="staff-icon" aria-hidden="true" viewBox="0 0 24 24"><circle cx="10.5" cy="10.5" r="7.5"/><path d="m16 16 5 5"/></svg>搜索</button>
            <a class="btn" href="${pageContext.request.contextPath}/one_page_student"><svg class="staff-icon" aria-hidden="true" viewBox="0 0 24 24"><path d="M4 4v6h6M4 10a8.3 8.3 0 1 1 1 6"/></svg>重置</a>
        </form>
        <button type="button" class="btn primary" data-open-dialog="addDialog"><svg class="staff-icon" aria-hidden="true" viewBox="0 0 24 24"><path d="M5 12h14M12 5v14"/></svg>添加学生</button>
    </div>
    <div class="panel">
        <div class="table-wrap">
            <table id="table" aria-label="学生档案">
                <thead>
                    <tr><th>学号</th><th>姓名</th><th>性别</th><th>入学日期</th><th>专业</th><th class="staff-operation">操作</th></tr>
                </thead>
                <tbody>
                <% if (students.isEmpty()) { %>
                    <tr><td class="empty" colspan="6"><%=key.isEmpty() ? "暂无学生档案" : "没有找到匹配的学生"%></td></tr>
                <% }
                    int row = 0;
                    for (Student stu : students) {
                        String formId = "student-" + (++row);
                        String id = SecurityUtil.escapeHtml(stu.getId());
                        String name = SecurityUtil.escapeHtml(stu.getName());
                        String sex = SecurityUtil.escapeHtml(stu.getSex());
                        String major = SecurityUtil.escapeHtml(stu.getMajor());
                %>
                    <tr>
                        <td class="mono"><%=id%></td>
                        <td>
                            <span data-preview><%=name%></span>
                            <input data-editor hidden form="<%=formId%>" name="stuname" aria-label="姓名" value="<%=name%>" maxlength="50" required>
                        </td>
                        <td>
                            <span data-preview><%=sex.isBlank() ? "—" : sex%></span>
                            <input data-editor hidden form="<%=formId%>" name="stusex" aria-label="性别" value="<%=sex%>" maxlength="50">
                        </td>
                        <td><%=SecurityUtil.escapeHtml(stu.getSchool_date())%></td>
                        <td>
                            <span data-preview><%=major.isBlank() ? "—" : major%></span>
                            <input data-editor hidden form="<%=formId%>" name="stumajor" aria-label="专业" value="<%=major%>" maxlength="50">
                        </td>
                        <td>
                            <div class="actions staff-actions">
                                <form id="<%=formId%>" class="actions" method="post" action="${pageContext.request.contextPath}/update_student" data-row-form>
                                    <input type="hidden" name="csrf_token" value="<%=csrf%>">
                                    <input type="hidden" name="index" value="<%=listPage.index()%>">
                                    <input type="hidden" name="key" value="<%=key%>">
                                    <input type="hidden" name="stuno" value="<%=id%>">
                                    <button type="button" class="link" data-preview data-edit>编辑</button>
                                    <button type="submit" class="link" data-editor hidden>保存</button>
                                    <button type="button" class="link" data-editor data-cancel hidden>取消</button>
                                </form>
                                <a class="link" data-preview href="${pageContext.request.contextPath}<%=SecurityUtil.escapeHtml(ListPage.scorePath(stu.getId()))%>">查看成绩</a>
                                <form data-preview method="post" action="${pageContext.request.contextPath}/delete_student"
                                      data-confirm="确定删除学生 <%=name%>（<%=id%>）及全部成绩？此操作无法撤销。">
                                    <input type="hidden" name="csrf_token" value="<%=csrf%>">
                                    <input type="hidden" name="index" value="<%=listPage.index()%>">
                                    <input type="hidden" name="key" value="<%=key%>">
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
        <%@ include file="/WEB-INF/teacher-pagination.jspf" %>
    </div>
    <dialog id="addDialog" aria-labelledby="add-title">
        <form action="${pageContext.request.contextPath}/add_student" method="post">
            <input type="hidden" name="csrf_token" value="<%=csrf%>">
            <div class="dialog-head">
                <h2 id="add-title">添加学生</h2>
                <button class="link" type="button" data-close-dialog aria-label="关闭">×</button>
            </div>
            <div class="dialog-body">
                <div class="field">
                    <label for="student-id">学号</label>
                    <input id="student-id" name="id" maxlength="50" required autofocus>
                </div>
                <div class="field">
                    <label for="student-name">姓名</label>
                    <input id="student-name" name="name" maxlength="50" required>
                </div>
                <div class="field">
                    <label for="student-sex">性别</label>
                    <input id="student-sex" name="sex" maxlength="50" placeholder="选填">
                </div>
                <div class="field">
                    <label for="student-major">专业</label>
                    <input id="student-major" name="major" maxlength="50" placeholder="选填">
                </div>
                <div class="field">
                    <label for="student-month">入学日期</label>
                    <input id="student-month" type="month" name="school_date">
                </div>
                <p class="muted">添加成功后，系统会生成初始密码，仅显示一次。</p>
            </div>
            <div class="dialog-foot">
                <button type="button" class="btn" data-close-dialog>取消</button>
                <button type="submit" class="btn primary">添加</button>
            </div>
        </form>
    </dialog>
    <% } %>
</main>
</body>
</html>
