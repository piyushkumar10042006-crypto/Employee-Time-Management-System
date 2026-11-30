package com.timemanagement.web.listener;

import com.timemanagement.db.DBConnection;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Application Lifecycle Listener for Jakarta EE / Tomcat 10.1.
 * Initializes database pool verification on startup and guarantees graceful
 * shutdown of the HikariCP connection pool on application undeployment or container stop.
 */
@WebListener
public class AppContextListener implements ServletContextListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(AppContextListener.class);

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        LOGGER.info("Starting Employee Time Management Servlet Backend...");
        try {
            // Verify HikariCP connection pool initialization
            DBConnection.getInstance();
            LOGGER.info("HikariCP connection pool initialized successfully for Servlet Backend.");
        } catch (Exception ex) {
            LOGGER.error("Failed to initialize HikariCP connection pool during context startup: {}", ex.getMessage(), ex);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        LOGGER.info("Shutting down Employee Time Management Servlet Backend...");
        try {
            DBConnection.getInstance().closePool();
            LOGGER.info("HikariCP connection pool cleanly closed.");
        } catch (Exception ex) {
            LOGGER.warn("Notice: Exception while closing HikariCP connection pool on context destroy: {}", ex.getMessage());
        }
    }
}
