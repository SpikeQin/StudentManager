<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="vo.Student" %>
<%
    Object info = session.getAttribute("info");
    if (!(info instanceof Student)) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
    Student account = (Student) info;
    String profileType = "student";
    String profileRole = "学生";
    String profileMajor = account.getMajor();
    String enrollment = account.getSchool_date();
%>
<%@ include file="/WEB-INF/personal.jspf" %>
