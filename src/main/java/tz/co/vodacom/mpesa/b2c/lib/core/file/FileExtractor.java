package tz.co.vodacom.mpesa.b2c.lib.core.file;

import org.springframework.web.multipart.MultipartFile;
import tz.co.vodacom.mpesa.b2c.lib.core.file.dto.BaseFileRow;
import tz.co.vodacom.mpesa.b2c.lib.core.file.dto.FileExtractionResult;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Reads the rows of a file into row DTOs. It validates the file first, like {@link FileValidator}, then
 * converts and validates every row.
 *
 * <p>Two ways to use it:
 * <ul>
 *   <li><b>On demand</b>, for small files: {@link #extract(MultipartFile)} returns when the file is read.</li>
 *   <li><b>In the background</b>, for big files: {@link #extractInBackground(MultipartFile)} checks the file
 *       straight away (so a wrong file is still a {@code 400} to the caller), then reads the rows on
 *       another thread and completes the future with the result.</li>
 * </ul>
 * Implement it by extending {@code ExcelFileExtractor}.
 *
 * @param <T> the row DTO
 * @author godfrey.steven
 * @since 0.4.0
 */
public interface FileExtractor<T extends BaseFileRow> extends FileValidator {

    /** Validates and reads an upload. */
    FileExtractionResult<T> extract(MultipartFile file);

    /** Validates and reads a file on disk. */
    FileExtractionResult<T> extract(Path file);

    /**
     * Validates the upload now, copies it to a private temporary file, and reads it in the background.
     * The copy is deleted when the reading ends. The future fails with the exception if reading fails.
     */
    CompletableFuture<FileExtractionResult<T>> extractInBackground(MultipartFile file);

    /** Validates now and reads in the background a file on disk, which the caller keeps and deletes. */
    CompletableFuture<FileExtractionResult<T>> extractInBackground(Path file);

    /** The headers, in field order: for writing the template. */
    List<String> headers();
}
