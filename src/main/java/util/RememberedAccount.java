package util;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** 登录表单的账号预填偏好，只保存账号名称。 */
public final class RememberedAccount {
    private static final String NAME = "rememberedAccount";
    private static final int SEVEN_DAYS = 7 * 24 * 60 * 60;

    private RememberedAccount() {}

    private static Cookie find(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (name.equals(cookie.getName())) return cookie;
            }
        }
        return null;
    }

    public static String read(HttpServletRequest request) {
        Cookie cookie = find(request, NAME);
        if (cookie == null) return "";
        try {
            return URLDecoder.decode(cookie.getValue(), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }

    public static void save(HttpServletRequest request, HttpServletResponse response, String account) {
        write(request, response, NAME, URLEncoder.encode(account, StandardCharsets.UTF_8), appPath(request), SEVEN_DAYS);
    }

    public static void forget(HttpServletRequest request, HttpServletResponse response) {
        if (find(request, NAME) != null) {
            write(request, response, NAME, "", appPath(request), 0);
        }
    }

    public static void clearLegacyCookie(HttpServletRequest request, HttpServletResponse response) {
        // 旧版应用将此 Cookie 写在根路径，删除时路径必须相同。
        if (find(request, "name") != null) {
            write(request, response, "name", "", "/", 0);
        }
    }

    private static String appPath(HttpServletRequest request) {
        String path = request.getContextPath();
        return path.isEmpty() ? "/" : path;
    }

    private static void write(HttpServletRequest request, HttpServletResponse response, String name,
                              String value, String path, int maxAge) {
        Cookie cookie = new Cookie(name, value);
        cookie.setPath(path);
        cookie.setMaxAge(maxAge);
        cookie.setHttpOnly(true);
        cookie.setSecure(request.isSecure());
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);
    }
}
