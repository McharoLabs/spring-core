package tz.co.vodacom.mpesa.b2c.lib.core.file.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * Limits for file uploads ({@code b2c.file.*}). The values here are the defaults.
 *
 * @author godfrey.steven
 * @since 0.4.0
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "b2c.file")
public class FileProperties {

    /** Biggest file accepted. Keep {@code spring.servlet.multipart.max-file-size} at least this big. */
    private DataSize maxSize = DataSize.ofMegabytes(10);

    /** Most data rows a file may have (the header not counted). */
    private int maxRows = 50_000;

    /** Most errors kept in a result; rows after that are still counted as invalid. */
    private int maxErrors = 100;

    private final Background background = new Background();

    @Getter
    @Setter
    public static class Background {

        /** Files read at the same time in the background. */
        private int threads = 4;

        /** Files waiting for a thread; past this, uploads get {@code 503} until one finishes. */
        private int queueCapacity = 50;
    }
}
