<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="vo.Teacher" %>
<%
    Object info = session.getAttribute("info");
    if (!(info instanceof Teacher)) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
    Teacher account = (Teacher) info;
    String profileType = "teacher";
    String profileRole = "admin".equals(account.getRole()) ? "管理员" : "教师";
    String profileMajor = null;
    String enrollment = null;
%>
<%@ include file="/WEB-INF/personal.jspf" %>
