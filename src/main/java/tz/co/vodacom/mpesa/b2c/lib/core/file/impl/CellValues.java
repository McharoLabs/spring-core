package tz.co.vodacom.mpesa.b2c.lib.core.file.impl;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.util.NumberToTextConverter;
import org.jsoup.Jsoup;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads a cell as clean text and converts text to a field's type.
 *
 * @author godfrey.steven
 * @since 0.4.0
 */
final class CellValues {

    private static final Set<Class<?>> TYPES = Set.of(String.class, Integer.class, Long.class, BigDecimal.class,
            Double.class, Boolean.class, LocalDate.class, LocalDateTime.class);

    private CellValues() {
    }

    static void checkSupported(Field field) {
        Class<?> type = field.getType();
        if (!TYPES.contains(type) && !type.isEnum()) {
            throw new IllegalStateException("@FileColumn field %s has unsupported type %s (use a wrapper such as "
                    .formatted(field.getName(), type.getSimpleName()) + "Long, not long)");
        }
    }

    /**
     * The cell as text, or {@code null} when blank. Numbers keep every digit ({@code 255712345678}, not
     * {@code 2.55712E+11}); formulas give their last computed value; HTML tags and control characters are
     * removed, so a cell cannot carry markup into the database.
     */
    static String text(Cell cell) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        String value = switch (type) {
            case STRING -> cell.getRichStringCellValue().getString();
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? cell.getLocalDateTimeCellValue().toString()
                    : NumberToTextConverter.toText(cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> null;
        };
        return clean(value);
    }

    static String clean(String value) {
        if (value == null) {
            return null;
        }
        String text = value.indexOf('<') >= 0 || value.indexOf('&') >= 0 ? Jsoup.parseBodyFragment(value).text() : value;
        text = text.replaceAll("\\p{Cntrl}", " ").strip();
        return text.isEmpty() ? null : text;
    }

    /** Converts {@code text} to {@code type}; the exception's message is what the user sees. */
    static Object convert(String text, Class<?> type) {
        if (text == null || type == String.class) {
            return text;
        }
        try {
            if (type == Long.class) {
                return number(text).longValueExact();
            }
            if (type == Integer.class) {
                return number(text).intValueExact();
            }
            if (type == BigDecimal.class) {
                return number(text);
            }
            if (type == Double.class) {
                return number(text).doubleValue();
            }
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException(type == Long.class || type == Integer.class
                    ? "must be a whole number" : "must be a number");
        }
        if (type == Boolean.class) {
            return switch (text.toLowerCase(Locale.ROOT)) {
                case "true", "yes", "y", "1" -> true;
                case "false", "no", "n", "0" -> false;
                default -> throw new IllegalArgumentException("must be yes or no");
            };
        }
        try {
            if (type == LocalDate.class) {
                return text.contains("T") ? LocalDateTime.parse(text).toLocalDate() : LocalDate.parse(text);
            }
            if (type == LocalDateTime.class) {
                return text.contains("T") ? LocalDateTime.parse(text) : LocalDate.parse(text).atStartOfDay();
            }
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("must be a date (yyyy-mm-dd)");
        }
        return enumValue(text, type);
    }

    private static BigDecimal number(String text) {
        return new BigDecimal(text.replace(",", "").replace(" ", ""));
    }

    private static Object enumValue(String text, Class<?> type) {
        String wanted = Column.key(text);
        for (Object constant : type.getEnumConstants()) {
            if (Column.key(((Enum<?>) constant).name()).equals(wanted)) {
                return constant;
            }
        }
        throw new IllegalArgumentException("must be one of " + Arrays.stream(type.getEnumConstants())
                .map(c -> ((Enum<?>) c).name()).collect(Collectors.joining(", ")));
    }
}
