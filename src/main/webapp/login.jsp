<%@ page import="util.SecurityUtil,util.RememberedAccount" %>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
    RememberedAccount.clearLegacyCookie(request, response);
    String rememberedAccount = RememberedAccount.read(request);
    String error = request.getParameter("error");
    String message = "";
    if (error != null) {
        switch (error) {
            case "empty":      message = "请输入账号和密码。"; break;
            case "code_empty": message = "请输入图片中的 4 位数字。"; break;
            case "code_wrong": message = "验证码有误或已过期，请按新图片重新输入。"; break;
            case "credential": message = "账号或密码有误，请检查后重试。"; break;
            case "system":     message = "系统暂时无法登录，请稍后重试。"; break;
        }
    }
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>账号登录 · 教务管理系统</title>
    <link href="resources/css/login.css" rel="stylesheet">
</head>
<body>
<main class="login-container">
    <header class="login-banner">
        <h1>教务管理系统</h1>
        <dl class="role-guide">
            <dt>学生</dt><dd>查看个人成绩与教学公告</dd>
            <dt>教师</dt><dd>维护学生信息，录入与统计成绩</dd>
            <dt>管理员</dt><dd>管理教师账号与操作日志</dd>
        </dl>
    </header>
    <section class="login-box" aria-labelledby="login-title">
        <h2 id="login-title">账号登录</h2>
        <% if (!message.isEmpty()) { %>
        <p class="login-error" role="alert"><%= message %></p>
        <% } %>
        <form action="${pageContext.request.contextPath}/check_login" method="post">
            <input type="hidden" name="csrf_token" value="<%= SecurityUtil.refreshCsrfToken(session) %>">
            <div class="field">
                <label for="user">账号</label>
                <input id="user" type="text" name="user" placeholder="学号、教师号或管理员账号" autocomplete="username"
                       value="<%= SecurityUtil.escapeHtml(rememberedAccount) %>" required>
            </div>
            <div class="field">
                <label for="password">密码</label>
                <input id="password" type="password" name="password" autocomplete="current-password" required>
            </div>
            <div class="field">
                <label for="code">验证码</label>
                <div class="code-row">
                    <input id="code" type="text" name="code" placeholder="4 位数字" inputmode="numeric" maxlength="4"
                           pattern="[0-9]{4}" autocomplete="off" required>
                    <button class="code-refresh" type="button" aria-label="更换验证码图片" onclick="refreshCode()">
                        <img id="codeImg" src="code.jsp" width="80" height="30" alt="图形验证码">
                        <span>换一张</span>
                    </button>
                </div>
            </div>
            <div class="extra">
                <label><input type="checkbox" name="remember" value="true"<%= rememberedAccount.isEmpty() ? "" : " checked" %>>记住账号</label>
                <a href="forget.jsp">忘记密码</a>
            </div>
            <button type="submit" class="login-btn">登录</button>
        </form>
    </section>
</main>
<script>
    function refreshCode() {
        document.getElementById("codeImg").src = "code.jsp?" + Math.random();
        var input = document.getElementById("code");
        input.value = "";
        input.focus();
    }
</script>
</body>
</html>
