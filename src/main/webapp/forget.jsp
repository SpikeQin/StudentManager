<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <%@ include file="/WEB-INF/head.jspf" %>
    <title>忘记密码 · 蚀山教务管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/login.css">
</head>
<body class="login-page">
<main class="login-box">
    <h1 class="brand"><%@ include file="/WEB-INF/brand.jspf" %></h1>
    <div class="panel card">
        <nav class="login-nav" aria-label="账号服务">
            <a href="login.jsp">登录</a>
            <a href="forget.jsp" aria-current="page">忘记密码</a>
        </nav>
        <section class="recovery">
            <h2>联系管理员重置密码</h2>
            <p class="muted">请向学校的教务管理员提供姓名和账号，核实身份后申请重置密码。无需提供原密码。</p>
            <p class="muted">使用新密码登录后，请在「个人中心」中修改密码。</p>
            <a class="btn primary" href="login.jsp">返回登录</a>
        </section>
    </div>
</main>
</body>
</html>
