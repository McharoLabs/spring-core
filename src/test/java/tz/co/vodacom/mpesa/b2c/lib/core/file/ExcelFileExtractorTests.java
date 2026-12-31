package tz.co.vodacom.mpesa.b2c.lib.core.file;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.BadRequestException;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.PayloadTooLargeException;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.UnprocessableEntityException;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.UnsupportedMediaTypeException;
import tz.co.vodacom.mpesa.b2c.lib.core.file.annotation.FileColumn;
import tz.co.vodacom.mpesa.b2c.lib.core.file.config.FileProperties;
import tz.co.vodacom.mpesa.b2c.lib.core.file.dto.BaseFileRow;
import tz.co.vodacom.mpesa.b2c.lib.core.file.dto.FileExtractionResult;
import tz.co.vodacom.mpesa.b2c.lib.core.file.dto.RowErrors;
import tz.co.vodacom.mpesa.b2c.lib.core.file.impl.ExcelFileExtractor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExcelFileExtractorTests {

    enum Kind { MOBILE, BANK_ACCOUNT }

    @Getter
    @Setter
    static class PaymentRow extends BaseFileRow {
        @FileColumn("full_name") @NotBlank
        private String fullName;

        @FileColumn("phone_number") @Pattern(regexp = "255\\d{9}", message = "must start with 255 and have 12 digits")
        private String phoneNumber;

        @FileColumn("amount")
        private BigDecimal amount;

        @FileColumn("kind")
        private Kind kind;

        @FileColumn(value = "pay_date", required = false)
        private LocalDate payDate;
    }

    static class PaymentFileExtractor extends ExcelFileExtractor<PaymentRow> {
        PaymentFileExtractor() {
            super(PaymentRow.class);
        }

        @Override
        protected void normalizeRow(PaymentRow row) {
            if (row.getPhoneNumber() != null && row.getPhoneNumber().matches("0\\d{9}")) {
                row.setPhoneNumber("255" + row.getPhoneNumber().substring(1));
            }
        }

        @Override
        protected void validateRow(PaymentRow row, RowErrors errors) {
            if (row.getAmount() != null && row.getAmount().signum() <= 0) {
                errors.reject("amount", "must be more than 0");
            }
        }
    }

    private static final ValidatorFactory VALIDATION = Validation.buildDefaultValidatorFactory();

    private PaymentFileExtractor extractor;

    @BeforeEach
    void setUp() {
        extractor = new PaymentFileExtractor();
        extractor.setValidator(VALIDATION.getValidator());
    }

    @AfterAll
    static void closeValidation() {
        VALIDATION.close();
    }

    @Test
    void readsRowsByHeaderInAnyOrderAndConvertsTypes() {
        var file = xlsx(new Object[][]{
                {"Amount", "KIND", "Phone Number", "full-name"},
                {1500.5, "bank account", 255712345678d, " Asha <b>Juma</b> "},
                {},
                {20, "mobile", "0754000111", "A&B Traders"}});

        FileExtractionResult<PaymentRow> result = extractor.extract(file);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.rows()).hasSize(2);
        PaymentRow first = result.rows().getFirst();
        assertThat(first.getRowNumber()).isEqualTo(2);
        assertThat(first.getFullName()).isEqualTo("Asha Juma");
        assertThat(first.getPhoneNumber()).isEqualTo("255712345678");
        assertThat(first.getAmount()).isEqualByComparingTo("1500.5");
        assertThat(first.getKind()).isEqualTo(Kind.BANK_ACCOUNT);
        assertThat(first.getPayDate()).isNull();
        assertThat(result.rows().get(1).getRowNumber()).isEqualTo(4);
        assertThat(result.rows().get(1).getFullName()).isEqualTo("A&B Traders");
        assertThat(result.rows().get(1).getPhoneNumber()).isEqualTo("255754000111");   // normalizeRow ran before @Pattern
    }

    @Test
    void readsAnOptionalColumnWhenPresent() {
        var file = xlsx(new Object[][]{
                {"full_name", "phone_number", "amount", "kind", "pay_date"},
                {"Asha", "255712345678", 10, "MOBILE", "2026-12-31"}});

        assertThat(extractor.extract(file).orThrow().getFirst().getPayDate()).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Test
    void collectsEveryBadValueAndOrThrowReportsThem() {
        var file = xlsx(new Object[][]{
                {"full_name", "phone_number", "amount", "kind"},
                {"", "12345", 10, "MOBILE"},
                {"Juma", "255712345678", "ten", "MOBILE"},
                {"Neema", "255712345678", -5, "CASH"},
                {"Asha", "255712345678", -5, "MOBILE"},
                {"Ok", "255712345678", 5, "MOBILE"}});

        FileExtractionResult<PaymentRow> result = extractor.extract(file);

        assertThat(result.rows()).extracting(PaymentRow::getFullName).containsExactly("Ok");
        assertThat(result.invalidRows()).isEqualTo(4);
        assertThat(result.errors()).extracting(e -> e.location() + ": " + e.message()).contains(
                "row 2, full_name: must not be blank",
                "row 2, phone_number: must start with 255 and have 12 digits",
                "row 3, amount: must be a number",
                "row 4, kind: must be one of MOBILE, BANK_ACCOUNT",
                "row 5, amount: must be more than 0");
        assertThatThrownBy(result::orThrow)
                .isInstanceOf(UnprocessableEntityException.class)
                .hasMessage("4 of 5 rows are invalid")
                .satisfies(e -> assertThat(((UnprocessableEntityException) e).getErrors())
                        .containsEntry("row 3, amount", "must be a number"));
    }

    @Test
    void namesEveryMissingRequiredColumn() {
        var file = xlsx(new Object[][]{{"full_name", "amount"}, {"Asha", 10}});

        assertThatThrownBy(() -> extractor.validate(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("The file is missing columns: phone_number, kind");
    }

    @Test
    void refusesWhatIsNotARealXlsx() {
        var renamed = new MockMultipartFile("file", "banks.xlsx", null, "bank_name,bank_code".getBytes());
        var csv = new MockMultipartFile("file", "banks.csv", null, "bank_name,bank_code".getBytes());

        assertThatThrownBy(() -> extractor.extract(renamed)).isInstanceOf(UnsupportedMediaTypeException.class)
                .hasMessage("The file is not a valid Excel (.xlsx) file");
        assertThatThrownBy(() -> extractor.extract(csv)).isInstanceOf(UnsupportedMediaTypeException.class);
    }

    @Test
    void refusesEmptyTooBigAndTooManyRows() {
        FileProperties limits = new FileProperties();
        limits.setMaxRows(1);
        extractor.setProperties(limits);
        var twoRows = xlsx(new Object[][]{
                {"full_name", "phone_number", "amount", "kind"},
                {"A", "255712345678", 1, "MOBILE"},
                {"B", "255712345678", 1, "MOBILE"}});
        var headerOnly = xlsx(new Object[][]{{"full_name", "phone_number", "amount", "kind"}});

        assertThatThrownBy(() -> extractor.validate(twoRows)).hasMessage("The file has more than 1 rows");
        assertThatThrownBy(() -> extractor.validate(headerOnly)).hasMessage("The file has no rows");
        assertThatThrownBy(() -> extractor.validate(new MockMultipartFile("file", "x.xlsx", null, new byte[0])))
                .hasMessage("Upload a file");

        limits.setMaxSize(org.springframework.util.unit.DataSize.ofBytes(10));
        assertThatThrownBy(() -> extractor.validate(twoRows)).isInstanceOf(PayloadTooLargeException.class);
    }

    @Test
    void readsInTheBackgroundAndDeletesItsCopy(@TempDir Path dir) throws Exception {
        var file = xlsx(new Object[][]{
                {"full_name", "phone_number", "amount", "kind"},
                {"Asha", "255712345678", 10, "MOBILE"}});
        long tempFilesBefore = uploadCopies();

        FileExtractionResult<PaymentRow> result = extractor.extractInBackground(file).get(10, TimeUnit.SECONDS);

        assertThat(result.orThrow()).hasSize(1);
        assertThat(uploadCopies()).isEqualTo(tempFilesBefore);

        Path onDisk = dir.resolve("payments.xlsx");
        file.transferTo(onDisk);
        assertThat(extractor.extractInBackground(onDisk).get(10, TimeUnit.SECONDS).rows()).hasSize(1);
        assertThat(onDisk).exists();
    }

    @Test
    void aWrongFileFailsAtOnceEvenInTheBackground() {
        var file = xlsx(new Object[][]{{"something_else"}, {"x"}});

        assertThatThrownBy(() -> extractor.extractInBackground(file)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void listsTheHeadersForTheTemplate() {
        assertThat(extractor.headers()).containsExactly("full_name", "phone_number", "amount", "kind", "pay_date");
    }

    private static long uploadCopies() throws IOException {
        try (var files = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
            return files.filter(p -> p.getFileName().toString().startsWith("b2c-upload-")).count();
        }
    }

    private static MockMultipartFile xlsx(Object[][] rows) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); var out = new ByteArrayOutputStream()) {
            XSSFSheet sheet = workbook.createSheet();
            for (int r = 0; r < rows.length; r++) {
                XSSFRow row = sheet.createRow(r);
                for (int c = 0; c < rows[r].length; c++) {
                    Object value = rows[r][c];
                    if (value instanceof Number number) {
                        row.createCell(c).setCellValue(number.doubleValue());
                    } else {
                        row.createCell(c).setCellValue((String) value);
                    }
                }
            }
            workbook.write(out);
            return new MockMultipartFile("file", "payments.xlsx", null, out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
