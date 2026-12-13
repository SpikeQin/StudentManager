package util;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ListPageTest {
    @Test
    public void logPaginationUsesTwentyRowsAndRetainsTheSelectedTab() {
        assertEquals(new ListPage(1, 1), ListPage.of("2", 0, 20));
        assertEquals(new ListPage(1, 1), ListPage.of("-5", 20, 20));
        assertEquals(new ListPage(1, 2), ListPage.of("bad", 21, 20));
        assertEquals(new ListPage(2, 2), ListPage.of("99", 40, 20));
        assertEquals("/admin_dashboard?tab=logs&index=", ListPage.pagePrefix("/admin_dashboard?tab=logs"));
    }
}
