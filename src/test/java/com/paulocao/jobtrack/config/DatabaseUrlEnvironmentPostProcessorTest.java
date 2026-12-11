package com.paulocao.jobtrack.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseUrlEnvironmentPostProcessorTest {

    @Test
    void convertsANeonStyleConnectionString() {
        Map<String, String> props = DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties(
                "postgresql://neondb_owner:s3cret@ep-cool-name-123.us-east-2.aws.neon.tech/neondb?sslmode=require&channel_binding=require");

        assertThat(props.get("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://ep-cool-name-123.us-east-2.aws.neon.tech/neondb?sslmode=require");
        assertThat(props.get("spring.datasource.username")).isEqualTo("neondb_owner");
        assertThat(props.get("spring.datasource.password")).isEqualTo("s3cret");
    }

    @Test
    void keepsThePortAndDecodesSpecialCharactersInThePassword() {
        Map<String, String> props = DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties(
                "postgres://app:p%40ss%3Aword@db.example.com:6543/jobtrack");

        assertThat(props.get("spring.datasource.url")).isEqualTo("jdbc:postgresql://db.example.com:6543/jobtrack");
        assertThat(props.get("spring.datasource.password")).isEqualTo("p@ss:word");
    }

    @Test
    void forgivesQuotesAndThePsqlCommandAroundTheString() {
        String expected = "jdbc:postgresql://host/db?sslmode=require";
        for (String pasted : new String[]{
                "psql 'postgresql://u:p@host/db?sslmode=require'",
                "  \"postgresql://u:p@host/db?sslmode=require\"  ",
                "'postgresql://u:p@host/db?sslmode=require'"}) {
            assertThat(DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties(pasted).get("spring.datasource.url"))
                    .isEqualTo(expected);
        }
    }

    @Test
    void inProductionAMissingDatabaseUrlFailsWithAClearMessage() {
        MockEnvironment prod = new MockEnvironment();
        prod.setActiveProfiles("postgres", "prod");

        assertThatThrownBy(() -> new DatabaseUrlEnvironmentPostProcessor().postProcessEnvironment(prod, new SpringApplication()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DATABASE_URL");
    }

    @Test
    void explainsWhatIsWrongWithABadValue() {
        assertThatThrownBy(() -> DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties("mysql://u:p@host/db"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("postgresql://");
        assertThatThrownBy(() -> DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties("postgresql://host/db"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("username and password");
    }

    @Test
    void overridesTheDatasourceOnlyWhenDatabaseUrlIsSet() {
        DatabaseUrlEnvironmentPostProcessor processor = new DatabaseUrlEnvironmentPostProcessor();

        MockEnvironment without = new MockEnvironment().withProperty("spring.datasource.url", "jdbc:h2:mem:x");
        processor.postProcessEnvironment(without, new SpringApplication());
        assertThat(without.getProperty("spring.datasource.url")).isEqualTo("jdbc:h2:mem:x");

        MockEnvironment with = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:h2:mem:x")
                .withProperty("DATABASE_URL", "postgresql://u:p@host/db");
        processor.postProcessEnvironment(with, new SpringApplication());
        assertThat(with.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://host/db");
        assertThat(with.getProperty("spring.datasource.username")).isEqualTo("u");
    }
}
