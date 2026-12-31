package tz.co.vodacom.mpesa.b2c.lib.core.file.impl;

import tz.co.vodacom.mpesa.b2c.lib.core.file.annotation.FileColumn;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One {@link FileColumn} field of a row DTO.
 *
 * @author godfrey.steven
 * @since 0.4.0
 */
record Column(String header, String key, boolean required, Field field) {

    /** The {@code @FileColumn} fields of {@code rowType} and its superclasses, superclass fields first. */
    static List<Column> of(Class<?> rowType) {
        List<Class<?>> hierarchy = new ArrayList<>();
        for (Class<?> type = rowType; type != null && type != Object.class; type = type.getSuperclass()) {
            hierarchy.addFirst(type);
        }
        List<Column> columns = new ArrayList<>();
        for (Class<?> type : hierarchy) {
            for (Field field : type.getDeclaredFields()) {
                FileColumn annotation = field.getAnnotation(FileColumn.class);
                if (annotation == null) {
                    continue;
                }
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) {
                    throw new IllegalStateException("@FileColumn field %s.%s must not be static or final"
                            .formatted(type.getSimpleName(), field.getName()));
                }
                CellValues.checkSupported(field);
                field.setAccessible(true);
                columns.add(new Column(annotation.value().trim(), key(annotation.value()), annotation.required(), field));
            }
        }
        if (columns.isEmpty()) {
            throw new IllegalStateException(rowType.getSimpleName() + " has no @FileColumn field");
        }
        long distinct = columns.stream().map(Column::key).distinct().count();
        if (distinct != columns.size()) {
            throw new IllegalStateException(rowType.getSimpleName() + " has two @FileColumn with the same header");
        }
        return List.copyOf(columns);
    }

    /** {@code " Bank Name "}, {@code bank-name} and {@code BANK_NAME} all give {@code bank_name}. */
    static String key(String header) {
        return header.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s\\-_]+", "_");
    }
}
