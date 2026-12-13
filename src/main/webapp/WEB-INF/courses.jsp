<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="dao.CourseD, dao.CourseD.Role, util.SecurityUtil, util.AccountHome, java.time.Year" %>
<%! private static String h(String value) { return SecurityUtil.escapeHtml(value); } %>
<%
    CourseD.Page data = (CourseD.Page) request.getAttribute("coursePage");
    boolean admin = data.role() == Role.ADMIN;
    boolean student = data.role() == Role.STUDENT;
    boolean teacher = data.role() == Role.TEACHER;
    String title = admin ? "课程与开班" : student ? "选课与成绩" : "课程成绩录入";
    String token = h((String) session.getAttribute("csrf_token"));
    String context = request.getContextPath();
    String url = context + "/courses";
    String home = context + AccountHome.pathFor(session.getAttribute("info"));
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta name="viewport" content="width=device-width,initial-scale=1">
    <title><%=title%> · 教务管理系统</title>
    <link href="<%=context%>/resources/css/default.css" rel="stylesheet">
    <link href="<%=context%>/resources/css/courses.css" rel="stylesheet">
</head>
<body>
<div class="course-workspace">
    <nav aria-label="教务导航">
        <a href="<%=home%>">← 返回<%=admin ? "管理后台" : student ? "个人成绩" : "学生管理"%></a>
        <a href="<%=context%>/exit">退出登录</a>
    </nav>
    <main>
        <div class="course-title">
            <div>
                <h1><%=title%></h1>
                <p><%=admin ? "新建课程后，按学期分配教师和名额。关闭选课后，教师仍可录分。"
                        : student ? "每学期每门课只能选一个教学班。选课期间，尚未录分的课程可以退选。"
                        : "选择你任教的班级，录入 0 到 100 的整数成绩。保存后学生即可查看。"%></p>
            </div>
            <strong><%=student ? "已选 " + data.sections().stream().filter(CourseD.Section::selected).count()
                    : "教学班 " + data.sections().size()%></strong>
        </div>
        <% if (request.getAttribute("error") != null) { %>
            <div class="notice error" role="alert"><%=h((String)request.getAttribute("error"))%></div>
        <% } else if (request.getAttribute("notice") != null) { %>
            <div class="notice" role="status"><%=h((String)request.getAttribute("notice"))%></div>
        <% } %>
        <% if (admin) { %>
        <div class="course-admin">
            <form method="post" action="<%=url%>">
                <h2>新增课程</h2>
                <input type="hidden" name="csrf_token" value="<%=token%>">
                <label>课程名称<input type="text" name="name" placeholder="例如 数据库原理" maxlength="100" required></label>
                <button name="action" value="create">添加课程</button>
            </form>
            <form method="post" action="<%=url%>">
                <h2>创建教学班</h2>
                <input type="hidden" name="csrf_token" value="<%=token%>">
                <div class="course-choices">
                    <label>课程<select name="courseId" required>
                        <option value="">选择课程</option>
                        <% for (CourseD.Choice item : data.courses()) { %>
                        <option value="<%=h(item.id())%>"><%=h(item.name())%></option>
                        <% } %>
                    </select></label>
                    <label>任课教师<select name="teacherId" required>
                        <option value="">选择教师</option>
                        <% for (CourseD.Choice item : data.teachers()) { %>
                        <option value="<%=h(item.id())%>"><%=h(item.name())%> · <%=h(item.id())%></option>
                        <% } %>
                    </select></label>
                    <label>年份<input type="number" name="year" min="1000" max="9999" value="<%=Year.now().getValue()%>" required></label>
                    <label>学期<select name="season">
                        <option value="春">春季</option><option value="夏">夏季</option>
                        <option value="秋">秋季</option><option value="冬">冬季</option>
                    </select></label>
                    <label>容量<input type="number" name="capacity" min="1" max="1000" value="30" required></label>
                </div>
                <% if (data.teachers().isEmpty() || data.courses().isEmpty()) { %>
                    <p>开班前需要至少一门课程和一位普通教师。</p>
                <% } else { %>
                    <button name="action" value="section">创建并开放选课</button>
                <% } %>
            </form>
        </div>
        <% } %>
        <section>
            <div class="course-tools">
                <h2><%=teacher ? "我的教学班" : "教学班列表"%></h2>
                <% if (!data.sections().isEmpty()) { %>
                    <% if (student) { %><label><input type="checkbox" id="only-mine"> 只看已选</label><% } %>
                    <input id="course-filter" type="search" aria-label="筛选教学班" placeholder="搜索课程、学期或教师">
                <% } %>
            </div>
            <div class="table">
            <table>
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
                        <td>#<%=s.id()%></td>
                        <td><strong><%=h(s.course())%></strong></td>
                        <td><%=h(s.term())%></td>
                        <td><%=h(s.teacher())%></td>
                        <td><%=s.enrolled()%> / <%=s.capacity()%></td>
                        <td><span class="state <%=s.open() && !full ? "available" : ""%>">
                            <%=!s.open() ? "已关闭" : full ? "已满" : "可选"%>
                        </span></td>
                        <% if (student) { %>
                            <td><%=!s.selected() ? "—" : s.grade() == null ? "待录分" : s.grade().toString()%></td>
                        <% } %>
                        <td>
                            <% if (teacher) { %>
                                <a href="<%=url%>?sectionId=<%=s.id()%>#roster"><%=current ? "当前名单" : "查看名单"%></a>
                            <% } else if (student && s.inOtherClass()) { %>
                                已选其他班
                            <% } else if (student && (!s.open() || s.grade() != null || (!s.selected() && full))) { %>
                                <%=s.selected() ? "已选" : "—"%>
                            <% } else { %>
                                <form action="<%=url%>" method="post">
                                    <input type="hidden" name="csrf_token" value="<%=token%>">
                                    <input type="hidden" name="sectionId" value="<%=s.id()%>">
                                    <% if (admin) { %>
                                        <button name="action" value="<%=s.open() ? "close" : "open"%>" class="secondary">
                                            <%=s.open() ? "关闭选课" : "开放选课"%>
                                        </button>
                                    <% } else if (s.selected()) { %>
                                        <button name="action" value="drop" class="secondary" onclick="return confirm('确定退出该教学班？名额将立即释放。')">退课</button>
                                    <% } else { %>
                                        <button name="action" value="enroll">选课</button>
                                    <% } %>
                                </form>
                            <% } %>
                        </td>
                    </tr>
                <% } %>
                </tbody>
            </table>
            </div>
            <p id="no-courses" class="empty" <%=data.sections().isEmpty() ? "" : "hidden"%>>
                <%=data.sections().isEmpty() ? "暂无教学班" : "没有符合条件的教学班"%>
            </p>
        </section>
        <% if (data.current() != null) { CourseD.Section active = data.current(); %>
        <section id="roster">
            <h2><%=h(active.course())%> · <%=h(active.term())%> · #<%=active.id()%> 名单</h2>
            <p>已录入 <%=data.roster().stream().filter(m -> m.grade() != null).count()%> / <%=data.roster().size()%> 人</p>
            <% if (data.roster().isEmpty()) { %>
                <p class="empty">暂时没有学生选课。</p>
            <% } else { %>
            <%@ include file="oi-grades.jspf" %>
            <div class="table">
            <table>
                <thead><tr><th>学号</th><th>姓名</th><th>当前成绩</th><th>录分</th></tr></thead>
                <tbody>
                <% for (CourseD.Member member : data.roster()) { %>
                    <tr><td><%=h(member.id())%></td><td><%=h(member.name())%></td>
                        <td><%=member.grade() == null ? "待录分" : member.grade().toString()%></td>
                        <td>
                            <form action="<%=url%>" method="post">
                                <input type="hidden" name="csrf_token" value="<%=token%>">
                                <input type="hidden" name="sectionId" value="<%=active.id()%>">
                                <input type="hidden" name="studentId" value="<%=h(member.id())%>">
                                <input type="number" name="grade" min="0" max="100" required
                                       aria-label="<%=h(member.name())%>的成绩" placeholder="0–100"
                                       value="<%=member.grade() == null ? "" : member.grade().toString()%>">
                                <button name="action" value="grade">保存</button>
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
</div>
<script>
    const filter = document.getElementById('course-filter');
    const onlyMine = document.getElementById('only-mine');
    function filterSections() {
        const term = filter.value.trim().toLowerCase();
        let found = false;
        for (const row of document.getElementById('course-rows').rows) {
            const fields = Array.from(row.cells).slice(0, 4).map(cell => cell.textContent.toLowerCase());
            row.hidden = !fields.some(text => text.includes(term))
                || (onlyMine && onlyMine.checked && row.dataset.selected !== 'true');
            if (!row.hidden) found = true;
        }
        document.getElementById('no-courses').hidden = found;
    }
    if (filter) filter.addEventListener('input', filterSections);
    if (onlyMine) onlyMine.addEventListener('change', filterSections);
</script>
</body>
</html>
