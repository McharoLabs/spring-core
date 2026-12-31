package tz.co.vodacom.mpesa.b2c.lib.core.file;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.mock.web.MockMultipartFile;
import tz.co.vodacom.mpesa.b2c.lib.core.file.annotation.FileColumn;
import tz.co.vodacom.mpesa.b2c.lib.core.file.config.FileAutoConfiguration;
import tz.co.vodacom.mpesa.b2c.lib.core.file.dto.BaseFileRow;
import tz.co.vodacom.mpesa.b2c.lib.core.file.impl.ExcelFileExtractor;

import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileAutoConfigurationTests {

    @Getter
    @Setter
    static class NameRow extends BaseFileRow {
        @FileColumn("name") @NotBlank
        private String name;

        @FileColumn(value = "note", required = false)
        private String note;
    }

    static class NameFileExtractor extends ExcelFileExtractor<NameRow> {
        NameFileExtractor() {
            super(NameRow.class);
        }
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(FileAutoConfiguration.class, ValidationAutoConfiguration.class))
            .withBean(NameFileExtractor.class);

    @Test
    void wiresTheLimitsThePoolAndBeanValidationIntoEveryExtractor() {
        runner.withPropertyValues("b2c.file.max-rows=1").run(context -> {
            assertThat(context).hasBean(FileAutoConfiguration.EXECUTOR);
            NameFileExtractor extractor = context.getBean(NameFileExtractor.class);

            assertThat(extractor.extract(file(" ")).invalidRows()).isEqualTo(1);       // @NotBlank applied
            assertThatThrownBy(() -> extractor.validate(file("Asha", "Juma")))                  // b2c.file.max-rows
                    .hasMessage("The file has more than 1 rows");
            assertThat(extractor.extractInBackground(file("Asha")).get().rows()).hasSize(1);  // pool in use
        });
    }

    private static MockMultipartFile file(String... names) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); var out = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet();
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("name");
            header.createCell(1).setCellValue("note");
            for (int i = 0; i < names.length; i++) {
                var row = sheet.createRow(i + 1);
                row.createCell(0).setCellValue(names[i]);
                row.createCell(1).setCellValue("note " + i);
            }
            workbook.write(out);
            return new MockMultipartFile("file", "names.xlsx", null, out.toByteArray());
        }
    }
}
