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
    <%@ include file="/WEB-INF/head.jspf" %>
    <title>登录 · 蚀山教务管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/login.css">
    <script defer src="${pageContext.request.contextPath}/resources/js/login.js"></script>
</head>
<body class="login-page">
<main class="login-box">
    <h1 class="brand"><%@ include file="/WEB-INF/brand.jspf" %></h1>
    <div class="panel card">
        <nav class="login-nav" aria-label="账号服务">
            <a href="login.jsp" aria-current="page">登录</a>
            <a href="forget.jsp">忘记密码</a>
        </nav>
        <% if (!message.isEmpty()) { %>
            <p class="notice error" role="alert"><%=message%></p>
        <% } %>
        <form action="${pageContext.request.contextPath}/check_login" method="post">
            <input type="hidden" name="csrf_token" value="<%=SecurityUtil.refreshCsrfToken(session)%>">
            <div class="field">
                <label for="user">账号</label>
                <input id="user" type="text" name="user" placeholder="请输入学号、教师号或管理员账号" autocomplete="username"
                       value="<%=SecurityUtil.escapeHtml(rememberedAccount)%>" required>
            </div>
            <div class="field">
                <label for="password">密码</label>
                <div class="password-wrap">
                    <input id="password" type="password" name="password" placeholder="请输入密码" autocomplete="current-password" required>
                    <button id="show-password" type="button" aria-label="显示密码" aria-pressed="false" aria-controls="password">
                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true">
                            <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"/>
                            <circle cx="12" cy="12" r="3"/>
                            <path class="slash" d="M3 3l18 18"/>
                        </svg>
                    </button>
                </div>
            </div>
            <div class="field">
                <label for="code">验证码</label>
                <div class="code-row">
                    <input id="code" type="text" name="code" placeholder="请输入 4 位数字" inputmode="numeric"
                           maxlength="4" pattern="[0-9]{4}" autocomplete="off" required>
                    <button class="link code-refresh" type="button" aria-label="更换验证码图片">
                        <img id="codeImg" src="code.jsp" width="80" height="30" alt="图形验证码">
                        <span>换一张</span>
                    </button>
                </div>
            </div>
            <label class="remember"><input type="checkbox" name="remember" value="true"<%=rememberedAccount.isEmpty() ? "" : " checked"%>>记住账号</label>
            <button type="submit" class="btn primary">登录</button>
        </form>
    </div>
</main>
</body>
</html>
