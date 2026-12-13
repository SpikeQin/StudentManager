package util;

import org.h2.jdbc.JdbcConnection;
import org.junit.Test;
import servlet.DatabaseLifecycle;

import java.util.Map;
import java.util.Properties;

import static org.junit.Assert.*;

public class DBUtilTest {
    private static final Map<String, String> ENV = Map.of(
            "STUDENT_DB_URL", "jdbc:mysql://example.invalid/grades",
            "STUDENT_DB_USERNAME", "deployment",
            "STUDENT_DB_PASSWORD", "test-only");

    @Test
    public void environmentSupportsStandaloneConfigurationAndOverridesLocalDefaults() throws Exception {
        var local = new Properties();
        var configured = DBUtil.configure(local, ENV);
        assertEquals(ENV.get("STUDENT_DB_URL"), configured.getJdbcUrl());
        assertEquals("deployment", configured.getUsername());
        assertEquals("test-only", configured.getPassword());

        local.setProperty("db.url", "jdbc:mysql://example.invalid/local");
        local.setProperty("db.username", "local-user");
        local.setProperty("db.password", "local-password");
        var mixed = DBUtil.configure(local, Map.of("STUDENT_DB_PASSWORD", "override"));
        assertEquals(local.getProperty("db.url"), mixed.getJdbcUrl());
        assertEquals("local-user", mixed.getUsername());
        assertEquals("override", mixed.getPassword());
    }

    @Test
    public void testDatabaseIgnoresDeploymentVariables() throws Exception {
        var test = new Properties();
        try (var stream = DBUtil.class.getClassLoader().getResourceAsStream("db.properties")) {
            test.load(stream);
        }
        var config = DBUtil.configure(test, ENV);
        assertTrue(config.getJdbcUrl().startsWith("jdbc:h2:mem:"));
        assertEquals("sa", config.getUsername());
        assertEquals("", config.getPassword());
    }

    @Test
    public void closeReturnsConnectionAndUndeployReleasesThePool() throws Exception {
        DBUtil.close();
        JdbcConnection physical;
        try (var db = DBUtil.getConnection()) {
            assertTrue(db.getMetaData().getURL().startsWith("jdbc:h2:mem:"));
            physical = db.unwrap(JdbcConnection.class);
        }
        assertFalse(physical.isClosed());
        new DatabaseLifecycle().contextDestroyed(null);
        assertTrue(physical.isClosed());
        DBUtil.close();
    }
}
