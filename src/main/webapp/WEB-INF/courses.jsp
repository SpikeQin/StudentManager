<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="dao.CourseD, dao.CourseD.Role, util.SecurityUtil, java.time.Year" %>
<%! private static String h(String value) { return SecurityUtil.escapeHtml(value); } %>
<%
    CourseD.Page data = (CourseD.Page) request.getAttribute("coursePage");
    boolean admin = data.role() == Role.ADMIN;
    boolean student = data.role() == Role.STUDENT;
    boolean teacher = data.role() == Role.TEACHER;
    String title = admin ? "课程与教学班" : student ? "选课与成绩" : "课程成绩录入";
    String token = h((String) session.getAttribute("csrf_token"));
    String context = request.getContextPath();
    String url = context + "/courses";
    boolean canCreate = !data.teachers().isEmpty() && !data.courses().isEmpty();
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <%@ include file="/WEB-INF/head.jspf" %>
    <title><%=title%> · 蚀山教务管理系统</title>
    <link href="<%=context%>/resources/css/courses.css" rel="stylesheet">
    <script defer src="<%=context%>/resources/js/courses.js"></script>
</head>
<body>
<% request.setAttribute("activeNav", "courses"); %>
<%@ include file="/WEB-INF/header.jspf" %>
<main class="container" id="main">
    <div class="page-head">
        <h1 class="page-title"><%=title%></h1>
        <span class="muted" aria-live="polite">
            共 <span id="section-count"><%=data.sections().size()%></span> 个教学班
            <% if (student) { %> · 已选 <%=data.sections().stream().filter(CourseD.Section::selected).count()%> 个<% } %>
        </span>
    </div>
    <% if (request.getAttribute("error") != null) { %>
        <div class="notice error" role="alert"><%=h((String)request.getAttribute("error"))%></div>
    <% } else if (request.getAttribute("notice") != null) { %>
        <div class="notice success" role="status"><%=h((String)request.getAttribute("notice"))%></div>
    <% } %>
    <% if (admin) { %>
        <dialog id="new-course" aria-labelledby="new-course-title">
            <form method="post" action="<%=url%>">
                <div class="dialog-head">
                    <h2 id="new-course-title">新增课程</h2>
                    <button class="link" type="button" data-close-dialog aria-label="关闭">×</button>
                </div>
                <div class="dialog-body">
                    <input type="hidden" name="csrf_token" value="<%=token%>">
                    <label class="field">课程名称<input type="text" name="name" placeholder="例如 数据库原理" maxlength="100" required autofocus></label>
                </div>
                <div class="dialog-foot">
                    <button type="button" class="btn" data-close-dialog>取消</button>
                    <button class="btn primary" name="action" value="create">添加课程</button>
                </div>
            </form>
        </dialog>
        <dialog id="new-section" aria-labelledby="new-section-title">
            <form method="post" action="<%=url%>">
                <div class="dialog-head">
                    <h2 id="new-section-title">创建教学班</h2>
                    <button class="link" type="button" data-close-dialog aria-label="关闭">×</button>
                </div>
                <div class="dialog-body">
                    <input type="hidden" name="csrf_token" value="<%=token%>">
                    <label class="field">课程<select name="courseId" required>
                        <option value="">选择课程</option>
                        <% for (CourseD.Choice item : data.courses()) { %>
                            <option value="<%=h(item.id())%>"><%=h(item.name())%></option>
                        <% } %>
                    </select></label>
                    <label class="field">任课教师<select name="teacherId" required>
                        <option value="">选择教师</option>
                        <% for (CourseD.Choice item : data.teachers()) { %>
                            <option value="<%=h(item.id())%>"><%=h(item.name())%> · <%=h(item.id())%></option>
                        <% } %>
                    </select></label>
                    <div class="course-choices">
                        <label class="field">年份<input type="number" name="year" min="1000" max="9999" value="<%=Year.now().getValue()%>" required></label>
                        <label class="field">学期<select name="season">
                            <option value="春">春季</option><option value="夏">夏季</option>
                            <option value="秋">秋季</option><option value="冬">冬季</option>
                        </select></label>
                        <label class="field">容量<input type="number" name="capacity" min="1" max="1000" value="30" required></label>
                    </div>
                </div>
                <div class="dialog-foot">
                    <button type="button" class="btn" data-close-dialog>取消</button>
                    <button class="btn primary" name="action" value="section">创建并开放选课</button>
                </div>
            </form>
        </dialog>
    <% } %>
    <div class="panel toolbar course-tools">
        <div class="actions">
            <label class="muted" for="course-filter">教学班</label>
            <input id="course-filter" type="search" placeholder="搜索班号、课程、学期或教师">
            <% if (student) { %>
                <label class="only-mine"><input type="checkbox" id="only-mine">只看已选</label>
            <% } %>
        </div>
        <% if (admin) { %>
        <div class="actions">
            <button class="btn" data-open-dialog="new-course">新增课程</button>
            <button class="btn primary" data-open-dialog="new-section" <%=canCreate ? "" : "disabled"%>>创建教学班</button>
        </div>
        <% } %>
    </div>
    <section class="panel" aria-label="教学班列表">
        <div class="table-wrap">
        <table class="section-table" aria-label="教学班">
            <thead><tr>
                <th>教学班</th><th>课程</th><th>学期</th><th>任课教师</th><th>已选 / 容量</th><th>状态</th>
                <% if (student) { %><th>我的成绩</th><% } %>
                <th>操作</th>
            </tr></thead>
            <tbody id="course-rows">
            <% for (CourseD.Section s : data.sections()) {
                boolean full = s.enrolled() >= s.capacity();
                boolean current = data.current() != null && s.id() == data.current().id();
            %>
                <tr data-selected="<%=s.selected()%>" class="<%=current ? "current" : ""%>">
                    <td class="mono muted">#<%=s.id()%></td>
                    <td><strong><%=h(s.course())%></strong></td>
                    <td><%=h(s.term())%></td>
                    <td><%=h(s.teacher())%></td>
                    <td><div class="enrollment">
                        <span class="mono"><%=s.enrolled()%> / <%=s.capacity()%></span>
                        <progress aria-label="选课人数" max="<%=s.capacity()%>" value="<%=s.enrolled()%>"></progress>
                    </div></td>
                    <td><span class="status <%=!s.open() ? "idle" : full ? "warning" : "success"%>">
                        <%=!s.open() ? "已关闭" : full ? "已满" : "可选"%>
                    </span></td>
                    <% if (student) { %>
                        <td><%=!s.selected() ? "—" : s.grade() == null ? "待录分" : s.grade().toString()%></td>
                    <% } %>
                    <td>
                        <% if (teacher) { %>
                            <a class="link" href="<%=url%>?sectionId=<%=s.id()%>#roster"><%=current ? "当前名单" : "查看名单"%></a>
                        <% } else if (student && s.inOtherClass()) { %>
                            已选其他班
                        <% } else if (student && (!s.open() || s.grade() != null || (!s.selected() && full))) { %>
                            <%=s.selected() ? "已选" : "—"%>
                        <% } else { %>
                            <form action="<%=url%>" method="post"<%=student && s.selected() ? " data-confirm=\"确定退出该教学班？名额将立即释放。\"" : ""%>>
                                <input type="hidden" name="csrf_token" value="<%=token%>">
                                <input type="hidden" name="sectionId" value="<%=s.id()%>">
                                <% if (admin) { %>
                                    <button name="action" value="<%=s.open() ? "close" : "open"%>" class="link">
                                        <%=s.open() ? "关闭选课" : "开放选课"%>
                                    </button>
                                <% } else if (s.selected()) { %>
                                    <button name="action" value="drop" class="link danger">退课</button>
                                <% } else { %>
                                    <button class="link" name="action" value="enroll">选课</button>
                                <% } %>
                            </form>
                        <% } %>
                    </td>
                </tr>
            <% } %>
            </tbody>
        </table>
        </div>
        <p id="no-courses" class="empty" role="status" <%=data.sections().isEmpty() ? "" : "hidden"%>>
            <%=data.sections().isEmpty() ? "暂无教学班" : "没有符合条件的教学班"%>
        </p>
        <p class="course-help muted"><%=admin ? (canCreate ? "关闭选课后，学生无法选退课，任课教师仍可录分。" : "开班前需要至少一门课程和一位普通教师。")
                : student ? "每学期每门课限选一个教学班。选课期间，尚未录分的课程可以退选。"
                : "选择教学班查看名单，录入 0 到 100 的整数成绩。保存后学生即可查看。"%></p>
    </section>
    <% if (data.current() != null) { CourseD.Section active = data.current(); %>
    <section id="roster" class="panel">
        <div class="toolbar">
            <h2><%=h(active.course())%> · <%=h(active.term())%> · #<%=active.id()%> 名单</h2>
            <p class="muted">已录入 <%=data.roster().stream().filter(m -> m.grade() != null).count()%> / <%=data.roster().size()%> 人</p>
        </div>
        <% if (data.roster().isEmpty()) { %>
            <p class="empty">暂时没有学生选课。</p>
        <% } else { %>
        <%@ include file="oi-grades.jspf" %>
        <div class="table-wrap">
        <table>
            <thead><tr><th>学号</th><th>姓名</th><th>当前成绩</th><th>录分</th></tr></thead>
            <tbody>
            <% for (CourseD.Member member : data.roster()) { %>
                <tr><td class="mono"><%=h(member.id())%></td><td><%=h(member.name())%></td>
                    <td><%=member.grade() == null ? "待录分" : member.grade().toString()%></td>
                    <td>
                        <form class="grade-form" action="<%=url%>" method="post">
                            <input type="hidden" name="csrf_token" value="<%=token%>">
                            <input type="hidden" name="sectionId" value="<%=active.id()%>">
                            <input type="hidden" name="studentId" value="<%=h(member.id())%>">
                            <input type="number" name="grade" min="0" max="100" required
                                   aria-label="<%=h(member.name())%>的成绩" placeholder="0–100"
                                   value="<%=member.grade() == null ? "" : member.grade().toString()%>">
                            <button class="btn primary" name="action" value="grade">保存</button>
                        </form>
                    </td>
                </tr>
            <% } %>
            </tbody>
        </table>
        </div>
        <% } %>
    </section>
    <% } %>
</main>
</body>
</html>
