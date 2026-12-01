package com.vicinc.gamedaytmbackend;

import com.vicinc.gamedaytmbackend.config.DatabaseUrlEnvironmentListener;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.bootstrap.DefaultBootstrapContext;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseUrlEnvironmentListenerTests {

    private final DatabaseUrlEnvironmentListener listener = new DatabaseUrlEnvironmentListener();

    @Test
    void convertsNeonPostgresqlUrlWithSslAndCredentials() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgresql://neondb_owner:my%2Bpass@ep-cool-123.eu-central-1.aws.neon.tech:5432/neondb");

        fireEvent(env);

        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://ep-cool-123.eu-central-1.aws.neon.tech:5432/neondb?sslmode=require");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("neondb_owner");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("my+pass");
    }

    @Test
    void preservesExistingQueryParametersOnPostgresUrl() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgres://user:secret@db.neon.tech/gameday?sslmode=require&channel_binding=require");

        fireEvent(env);

        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://db.neon.tech/gameday?sslmode=require&channel_binding=require");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("user");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("secret");
    }

    @Test
    void supportsJdbcUrlWithExplicitUsernameAndPasswordOverrides() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DATABASE_URL", "jdbc:postgresql://localhost:5432/gameday")
                .withProperty("DB_USERNAME", "customUser")
                .withProperty("DB_PASSWORD", "customPass");

        fireEvent(env);

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://localhost:5432/gameday");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("customUser");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("customPass");
    }

    private void fireEvent(MockEnvironment env) {
        SpringApplication app = new SpringApplication(GameDayTmBackendApplication.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        ApplicationEnvironmentPreparedEvent event = new ApplicationEnvironmentPreparedEvent(
                new DefaultBootstrapContext(),
                app,
                new String[0],
                env
        );
        listener.onApplicationEvent(event);
    }
}
