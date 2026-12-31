package tz.co.vodacom.mpesa.b2c.lib.core.pagination;

/**
 * Which way to page from the cursor.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public enum Direction {

    /** Items after the cursor (older to newer). */
    NEXT,

    /** Items before the cursor. */
    PREVIOUS
}
