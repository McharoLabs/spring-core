package tz.co.vodacom.mpesa.b2c.lib.core.file.config;

import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Map;

/**
 * Turns on file extraction when Apache POI is on the classpath: the {@code b2c.file.*} limits and the
 * thread pool that reads files in the background.
 *
 * @author godfrey.steven
 * @since 0.4.0
 */
@AutoConfiguration
@ConditionalOnClass(name = "org.apache.poi.xssf.usermodel.XSSFWorkbook")
@EnableConfigurationProperties(FileProperties.class)
public class FileAutoConfiguration {

    /** Bean name of the background pool; declare a bean with this name to use your own. */
    public static final String EXECUTOR = "fileExtractionExecutor";

    @Bean(name = EXECUTOR)
    @ConditionalOnMissingBean(name = EXECUTOR)
    @Qualifier(EXECUTOR)
    public ThreadPoolTaskExecutor fileExtractionExecutor(FileProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("file-extract-");
        executor.setCorePoolSize(properties.getBackground().getThreads());
        executor.setMaxPoolSize(properties.getBackground().getThreads());
        executor.setQueueCapacity(properties.getBackground().getQueueCapacity());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.setTaskDecorator(FileAutoConfiguration::withLogContext);
        return executor;
    }

    /** The caller's log context (trace id, user, ...) is kept in the background thread's log lines. */
    static Runnable withLogContext(Runnable task) {
        Map<String, String> context = MDC.getCopyOfContextMap();
        return () -> {
            Map<String, String> previous = MDC.getCopyOfContextMap();
            if (context != null) {
                MDC.setContextMap(context);
            }
            try {
                task.run();
            } finally {
                if (previous != null) {
                    MDC.setContextMap(previous);
                } else {
                    MDC.clear();
                }
            }
        };
    }
}
