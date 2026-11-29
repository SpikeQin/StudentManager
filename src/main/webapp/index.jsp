<%@ page import="util.AccountHome,jakarta.servlet.http.HttpSession" %>
<%@ page session="false" contentType="text/html;charset=UTF-8" %>
<%
    HttpSession currentSession = request.getSession(false);
    Object account = currentSession == null ? null : currentSession.getAttribute("info");
    response.sendRedirect(request.getContextPath() + AccountHome.pathFor(account));
%>
