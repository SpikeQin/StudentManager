package servlet;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import util.DBUtil;

/** 停止或重新部署 WAR 时，释放 JDBC 连接和连接池后台线程。 */
@WebListener
public class DatabaseLifecycle implements ServletContextListener {
    @Override
    public void contextDestroyed(ServletContextEvent event) {
        DBUtil.close();
    }
}
