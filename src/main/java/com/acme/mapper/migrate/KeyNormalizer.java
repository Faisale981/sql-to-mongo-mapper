package com.acme.mapper.migrate;

import java.math.BigDecimal;
import java.util.HexFormat;

/**
 * Turns join key values into comparable strings. JDBC may return {@code Integer} for one table and
 * {@code Long} for another for the same logical key; after normalisation both compare equal.
 */
public final class KeyNormalizer {

    private KeyNormalizer() {
    }

    /**
     * Normalises a key value.
     *
     * @param key a non-null value read through JDBC
     * @return a stable string representation
     */
    public static String norm(Object key) {
        if (key instanceof BigDecimal bd) {
            return bd.stripTrailingZeros().toPlainString();
        }
        if (key instanceof Number n) {
            return new BigDecimal(n.toString()).stripTrailingZeros().toPlainString();
        }
        if (key instanceof byte[] bytes) {
            return HexFormat.of().formatHex(bytes);
        }
        return String.valueOf(key);
    }
}
