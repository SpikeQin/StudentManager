package util;

import org.junit.Test;
import vo.Student;
import vo.Teacher;
import static org.junit.Assert.assertEquals;

public class AccountHomeTest {
    @Test
    public void visitorReturnsToLogin() {
        assertEquals("/login.jsp", AccountHome.pathFor(null));
    }

    @Test
    public void studentReturnsToGradePage() {
        assertEquals("/student/main.jsp", AccountHome.pathFor(new Student()));
    }

    @Test
    public void teacherAndAdministratorReturnToTheirOwnHomePages() {
        Teacher teacher = new Teacher();
        teacher.setRole("teacher");
        assertEquals("/one_page_student", AccountHome.pathFor(teacher));
        teacher.setRole("admin");
        assertEquals("/admin_dashboard?tab=logs", AccountHome.pathFor(teacher));
    }
}
