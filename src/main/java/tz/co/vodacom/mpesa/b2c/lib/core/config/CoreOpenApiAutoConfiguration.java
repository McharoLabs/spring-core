package tz.co.vodacom.mpesa.b2c.lib.core.config;

import tz.co.vodacom.mpesa.b2c.lib.core.openapi.ResponseWrapperCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * Registers the {@code @ResponseWrapper} schema customizer when springdoc is on the classpath.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
@AutoConfiguration
@ConditionalOnClass(OperationCustomizer.class)
public class CoreOpenApiAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ResponseWrapperCustomizer responseWrapperCustomizer() {
        return new ResponseWrapperCustomizer();
    }
}
