package util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** 学生、成绩与操作日志列表共用的页码边界和页内链接。 */
public record ListPage(int index, int pages) {
    public static final int SIZE = 10;

    public static ListPage of(String requested, int count) {
        return of(requested, count, SIZE);
    }

    public static ListPage of(String requested, int count, int pageSize) {
        int pages = Math.max(1, Math.ceilDiv(count, pageSize));
        int index;
        try {
            index = Integer.parseInt(requested);
        } catch (NumberFormatException ignored) {
            index = 1;
        }
        return new ListPage(Math.clamp(index, 1, pages), pages);
    }

    public static String studentPath(String key) {
        return "/one_page_student" + (key == null || key.isBlank() ? ""
                : "?key=" + URLEncoder.encode(key, StandardCharsets.UTF_8));
    }

    public static String scorePath(String id) {
        return "/one_page_score" + (id == null || id.isBlank() ? ""
                : "?id=" + URLEncoder.encode(id, StandardCharsets.UTF_8));
    }

    public static String pagePrefix(String path) {
        return path + (path.contains("?") ? "&" : "?") + "index=";
    }

    public static String returnTo(String path, String index) {
        if (index == null || !index.matches("[1-9][0-9]{0,8}")) {
            return path;
        }
        return pagePrefix(path) + index;
    }
}
