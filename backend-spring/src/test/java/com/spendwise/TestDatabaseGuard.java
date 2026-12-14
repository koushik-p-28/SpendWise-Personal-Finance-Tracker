package com.spendwise;

import org.flywaydb.core.Flyway;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Safety guard for test runs: fails fast before DataSource/Flyway initialization
 * unless spring.datasource.url targets a database whose name ends with "_test".
 */
@Component
public class TestDatabaseGuard
        implements BeanFactoryPostProcessor, EnvironmentAware, FlywayMigrationStrategy {

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        if (environment != null) {
            assertTestDatabaseUrl(environment.getProperty("spring.datasource.url"));
        }
    }

    @Override
    public void migrate(Flyway flyway) {
        assertTestDatabase(flyway);
        flyway.migrate();
    }

    public static void assertTestDatabase(Flyway flyway) {
        String url = resolveJdbcUrl(flyway);
        assertTestDatabaseUrl(url);
    }

    public static void assertTestDatabaseUrl(String jdbcUrl) {
        String dbName = extractDatabaseName(jdbcUrl);
        if (dbName == null || !dbName.endsWith("_test")) {
            throw new IllegalStateException(
                    "Refusing to run test migrations/clean on non-test database '"
                            + dbName + "' (url=" + jdbcUrl + "). Database name must end with '_test'.");
        }
    }

    static String extractDatabaseName(String jdbcUrl) {
        if (jdbcUrl == null || jdbcUrl.isBlank()) {
            return null;
        }
        String withoutQuery = jdbcUrl.split("\\?", 2)[0];
        int lastSlash = withoutQuery.lastIndexOf('/');
        if (lastSlash < 0 || lastSlash == withoutQuery.length() - 1) {
            return null;
        }
        return withoutQuery.substring(lastSlash + 1);
    }

    private static String resolveJdbcUrl(Flyway flyway) {
        String configuredUrl = flyway.getConfiguration().getUrl();
        if (configuredUrl != null && !configuredUrl.isBlank()) {
            return configuredUrl;
        }
        DataSource ds = flyway.getConfiguration().getDataSource();
        if (ds != null) {
            try (Connection conn = ds.getConnection()) {
                return conn.getMetaData().getURL();
            } catch (SQLException ex) {
                throw new IllegalStateException("Failed to inspect test DataSource URL", ex);
            }
        }
        return null;
    }
}
