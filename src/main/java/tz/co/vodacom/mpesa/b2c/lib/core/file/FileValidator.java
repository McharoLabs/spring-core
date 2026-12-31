package tz.co.vodacom.mpesa.b2c.lib.core.file;

import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;

/**
 * Checks that a file can be read, without reading its rows into objects.
 *
 * <p>It checks, in order, and throws at the first problem:
 * <ol>
 *   <li>a file was sent and is not empty ({@code 400});</li>
 *   <li>it is not bigger than {@code b2c.file.max-size} ({@code 413});</li>
 *   <li>it is a real Excel {@code .xlsx}: name, content and no macros ({@code 415});</li>
 *   <li>its first row has every required header ({@code 400}, naming the missing ones);</li>
 *   <li>it has at least one data row and at most {@code b2c.file.max-rows} ({@code 400}).</li>
 * </ol>
 * The values themselves are checked by {@link FileExtractor}.
 *
 * @author godfrey.steven
 * @since 0.4.0
 */
public interface FileValidator {

    /** Checks an upload; throws a spring-core {@code ApiException} if it cannot be accepted. */
    void validate(MultipartFile file);

    /** Checks a file already on disk. */
    void validate(Path file);
}
