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

@Configuration
public class MongoLiquibaseConfig {

    @Bean
    public InitializingBean mongoLiquibase(@Value("${spring.mongodb.uri}") String uri,
                                           @Value("${liquibase.change-log}") String changeLog,
                                           ResourceLoader resourceLoader) {
        ResourceAccessor resources = new SpringResourceAccessor(resourceLoader);
        return () -> Scope.child(Scope.Attr.resourceAccessor, resources, () -> update(uri, changeLog));
    }

    private static void update(String uri, String changeLog) throws LiquibaseException {
        Properties properties = new Properties();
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
