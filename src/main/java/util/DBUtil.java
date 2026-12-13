package util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.Properties;

/** Web 应用共用一个延迟创建的连接池。调用方使用 try-with-resources 归还连接。 */
public final class DBUtil {
    private static HikariDataSource pool;

    private DBUtil() {}

    public static Connection getConnection() throws SQLException {
        // 在同步块外借连接，避免所有并发请求排在同一把 Java 锁后。
        return dataSource().getConnection();
    }

    private static synchronized HikariDataSource dataSource() throws SQLException {
        if (pool == null) {
            Properties properties = new Properties();
            try (InputStream input = DBUtil.class.getClassLoader().getResourceAsStream("db.properties")) {
                if (input != null) properties.load(input);
            } catch (IOException e) {
                throw new SQLException("无法读取数据库配置", e);
            }
            HikariConfig config = configure(properties, System.getenv());
            try {
                pool = new HikariDataSource(config);
            } catch (RuntimeException e) {
                throw new SQLException("数据库连接池初始化失败，请检查数据库地址和账号配置", e);
            }
        }
        return pool;
    }

    static HikariConfig configure(Properties properties, Map<String, String> environment) throws SQLException {
        // 测试配置禁用环境覆盖，避免在运行测试时误用部署数据库。
        Map<String, String> env = Boolean.parseBoolean(properties.getProperty("db.allowEnvironment", "true"))
                ? environment : Map.of();
        String url = env.getOrDefault("STUDENT_DB_URL", properties.getProperty("db.url"));
        String user = env.getOrDefault("STUDENT_DB_USERNAME", properties.getProperty("db.username"));
        if (url == null || url.isBlank() || user == null || user.isBlank()) {
            throw new SQLException("请通过 STUDENT_DB_URL、STUDENT_DB_USERNAME 或 db.properties 配置数据库");
        }
        HikariConfig config = new HikariConfig();
        config.setPoolName("StudentManager");
        config.setDriverClassName(properties.getProperty("db.driver", "com.mysql.cj.jdbc.Driver"));
        config.setJdbcUrl(url);
        config.setUsername(user);
        config.setPassword(env.getOrDefault("STUDENT_DB_PASSWORD", properties.getProperty("db.password", "")));
        config.setMinimumIdle(1);
        config.setMaximumPoolSize(10);
        config.setConnectionTimeout(10_000);
        return config;
    }

    public static synchronized void close() {
        if (pool != null) {
            pool.close();
            pool = null;
        }
    }
}
