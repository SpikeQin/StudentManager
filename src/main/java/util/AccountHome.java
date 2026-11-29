package util;

import vo.Student;
import vo.Teacher;

/** 选择当前会话中已登录用户的首页地址。 */
public final class AccountHome {
    private AccountHome() {}

    public static String pathFor(Object account) {
        if (account instanceof Teacher teacher) {
            return "admin".equals(teacher.getRole()) ? "/admin_dashboard?tab=logs" : "/one_page_student";
        }
        return account instanceof Student ? "/student/main.jsp" : "/login.jsp";
    }
}
