package by.darkimpulsepoint.paymentservice.config;

import liquibase.Scope;
import liquibase.command.CommandScope;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.exception.LiquibaseException;
import liquibase.ext.mongodb.database.MongoClientDriver;
import liquibase.ext.mongodb.database.MongoConnection;
import liquibase.integration.spring.SpringResourceAccessor;
import liquibase.resource.ResourceAccessor;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;

import java.util.Properties;

/**
 * Runs the changelog on startup. Spring Boot does it only for a JDBC DataSource,
 * which MongoDB does not have, so Liquibase is started here.
 */
@Configuration
public class MongoLiquibaseConfig {

    @Bean
    public InitializingBean mongoLiquibase(@Value("${spring.mongodb.uri}") String uri,
                                           @Value("${liquibase.change-log}") String changeLog,
                                           ResourceLoader resourceLoader) {
        ResourceAccessor resources = new SpringResourceAccessor(resourceLoader);
        // Liquibase looks for changelog files with the accessor of the current scope
        return () -> Scope.child(Scope.Attr.resourceAccessor, resources, () -> update(uri, changeLog));
    }

    private static void update(String uri, String changeLog) throws LiquibaseException {
        Properties properties = new Properties();
        // without a name the extension looks for its version in its jar, which fails inside the executable jar
        properties.setProperty("appName", "payment-service-liquibase");
        MongoConnection connection = new MongoConnection();
        connection.open(uri, new MongoClientDriver(), properties);
        try (Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(connection)) {
            new CommandScope("update")
                    .addArgumentValue("database", database)
                    .addArgumentValue("changelogFile", changeLog)
                    .execute();
        }
    }
}
