package tz.co.vodacom.mpesa.b2c.lib.core.openapi;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.logging.DeferredLogs;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProdApiDocsGuardTests {

    private final ProdApiDocsGuard guard = new ProdApiDocsGuard(new DeferredLogs());

    @Test
    void prodSwitchesTheDocumentationOff() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.setActiveProfiles("prod");

        guard.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("springdoc.api-docs.enabled", Boolean.class)).isFalse();
        assertThat(environment.getProperty("springdoc.swagger-ui.enabled", Boolean.class)).isFalse();
        assertThat(environment.getProperty("scalar.enabled", Boolean.class)).isFalse();
    }

    @Test
    void prodWinsOverAServiceThatSwitchesItOn() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.setActiveProfiles("prod");
        environment.getPropertySources().addFirst(new MapPropertySource("forgotten",
                Map.of("springdoc.api-docs.enabled", true, "scalar.enabled", true)));

        guard.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("springdoc.api-docs.enabled", Boolean.class)).isFalse();
        assertThat(environment.getProperty("scalar.enabled", Boolean.class)).isFalse();
    }

    @Test
    void otherProfilesAreLeftAlone() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.setActiveProfiles("qa");

        guard.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().contains(ProdApiDocsGuard.SOURCE_NAME)).isFalse();
        assertThat(environment.getProperty("springdoc.api-docs.enabled")).isNull();
    }

    /** Through Spring Boot itself: registered in spring.factories, and sees --spring.profiles.active=prod. */
    @Test
    void bootAppliesItOnStartup() {
        SpringApplication application = new SpringApplication(Empty.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        try (ConfigurableApplicationContext context = application.run(
                "--spring.profiles.active=prod", "--springdoc.api-docs.enabled=true")) {
            assertThat(context.getEnvironment().getProperty("springdoc.api-docs.enabled", Boolean.class)).isFalse();
        }
    }

    static class Empty {
    }
}
