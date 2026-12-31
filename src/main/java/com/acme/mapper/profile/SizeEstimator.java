package com.acme.mapper.profile;

import com.acme.mapper.introspect.ColumnMeta;
import com.acme.mapper.introspect.TableMeta;
import java.sql.Types;

/** Rough estimate of the BSON size of one row, used to protect against oversized documents. */
public final class SizeEstimator {

    private static final int FIELD_OVERHEAD = 16;

    private SizeEstimator() {
    }

    /**
     * Estimates the number of bytes one row of the table would occupy as a BSON sub-document.
     *
     * @param table the table
     * @return estimated bytes, always positive
     */
    public static double estimateRowBytes(TableMeta table) {
        double total = 8;
        for (ColumnMeta c : table.columns()) {
            total += FIELD_OVERHEAD + bytes(c);
        }
        return total;
    }

    private static int bytes(ColumnMeta c) {
        return switch (c.jdbcType()) {
            case Types.BIT, Types.BOOLEAN, Types.TINYINT -> 1;
            case Types.SMALLINT -> 2;
            case Types.INTEGER -> 4;
            case Types.BIGINT, Types.FLOAT, Types.REAL, Types.DOUBLE, Types.DATE, Types.TIME, Types.TIMESTAMP -> 8;
            case Types.DECIMAL, Types.NUMERIC -> 16;
            case Types.CHAR, Types.VARCHAR, Types.NVARCHAR, Types.NCHAR -> Math.min(Math.max(c.size(), 1), 256);
            case Types.CLOB, Types.BLOB, Types.LONGVARCHAR, Types.LONGVARBINARY -> 1024;
            default -> 16;
        };
    }
}
