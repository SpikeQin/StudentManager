package util;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class RememberedAccountTest {
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);

    private Cookie writtenCookie() {
        ArgumentCaptor<Cookie> result = ArgumentCaptor.forClass(Cookie.class);
        verify(response).addCookie(result.capture());
        return result.getValue();
    }

    @Test
    public void remembersAccountOnThisAppForSevenDays() {
        when(request.getContextPath()).thenReturn("/student-manager");
        when(request.isSecure()).thenReturn(true);
        String account = "教务 A+B";
        RememberedAccount.save(request, response, account);
        Cookie cookie = writtenCookie();
        assertEquals("rememberedAccount", cookie.getName());
        assertEquals("/student-manager", cookie.getPath());
        assertEquals(604800, cookie.getMaxAge());
        assertEquals("Lax", cookie.getAttribute("SameSite"));
        assertTrue(cookie.isHttpOnly());
        assertTrue(cookie.getSecure());

        when(request.getCookies()).thenReturn(new Cookie[]{cookie});
        assertEquals(account, RememberedAccount.read(request));
    }

    @Test
    public void clearsSavedPreferenceWhenUnchecked() {
        when(request.getContextPath()).thenReturn("");
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie("rememberedAccount", "student")});
        RememberedAccount.forget(request, response);
        Cookie cookie = writtenCookie();
        assertEquals("rememberedAccount", cookie.getName());
        assertEquals("/", cookie.getPath());
        assertEquals(0, cookie.getMaxAge());
    }

    @Test
    public void expiresLegacyPreferenceAtItsOriginalPath() {
        when(request.getContextPath()).thenReturn("/student-manager");
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie("name", "")});
        assertEquals("", RememberedAccount.read(request));
        RememberedAccount.clearLegacyCookie(request, response);
        Cookie cookie = writtenCookie();
        assertEquals("name", cookie.getName());
        assertEquals("/", cookie.getPath());
        assertEquals(0, cookie.getMaxAge());
    }

    @Test
    public void missingOrDamagedPreferenceLeavesTheFormBlank() {
        assertEquals("", RememberedAccount.read(request));
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie("rememberedAccount", "%")});
        assertEquals("", RememberedAccount.read(request));
    }
}
