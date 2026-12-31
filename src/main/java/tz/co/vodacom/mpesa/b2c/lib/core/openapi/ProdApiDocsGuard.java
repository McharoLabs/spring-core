package tz.co.vodacom.mpesa.b2c.lib.core.openapi;

import org.apache.commons.logging.Log;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;

import java.util.Map;

/**
 * Switches the API documentation off whenever the {@code prod} profile is active, so no service needs to
 * remember it in its YAML. Every service that depends on spring-core gets it.
 *
 * <p>The values go in first place, above YAML, environment variables and command-line flags, so in prod the
 * documentation cannot be switched back on by mistake. Outside prod nothing changes.
 *
 * @author godfrey.steven
 * @since 0.3.1
 */
public class ProdApiDocsGuard implements EnvironmentPostProcessor, Ordered {

    public static final String PROD_PROFILE = "prod";
    public static final String SOURCE_NAME = "b2cProdApiDocsOff";

    /** springdoc's document and Swagger UI, and Scalar. */
    static final Map<String, Object> OFF = Map.of(
            "springdoc.api-docs.enabled", false,
            "springdoc.swagger-ui.enabled", false,
            "scalar.enabled", false);

    private final Log log;

    public ProdApiDocsGuard(DeferredLogFactory logFactory) {
        this.log = logFactory.getLog(ProdApiDocsGuard.class);
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (environment.acceptsProfiles(Profiles.of(PROD_PROFILE))) {
            environment.getPropertySources().addFirst(new MapPropertySource(SOURCE_NAME, OFF));
            log.info("Profile 'prod': API documentation (springdoc, Swagger UI, Scalar) switched off");
        }
    }

    /** After Boot has read the YAML and the active profiles. */
    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
