package com.acme.mapper.migrate;

import java.sql.Array;
import java.sql.Blob;
import java.sql.Clob;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/** Reads JDBC rows into case-insensitive maps, materialising LOBs while the result set is open. */
public final class JdbcRows {

    private JdbcRows() {
    }

    /**
     * Row mapper usable with {@code JdbcTemplate}.
     *
     * @param rs     result set positioned on a row
     * @param rowNum row number (unused)
     * @return the row as a map keyed by column label, ignoring case
     * @throws SQLException on JDBC errors
     */
    public static Map<String, Object> map(ResultSet rs, int rowNum) throws SQLException {
        ResultSetMetaData md = rs.getMetaData();
        Map<String, Object> row = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (int i = 1; i <= md.getColumnCount(); i++) {
            row.put(md.getColumnLabel(i), read(rs, i));
        }
        return row;
    }

    private static Object read(ResultSet rs, int index) throws SQLException {
        Object value = rs.getObject(index);
        if (value instanceof Clob clob) {
            return clob.getSubString(1, (int) clob.length());
        }
        if (value instanceof Blob blob) {
            return blob.getBytes(1, (int) blob.length());
        }
        if (value instanceof Array array) {
            Object content = array.getArray();
            return content instanceof Object[] items ? new ArrayList<>(Arrays.asList(items)) : content;
        }
        return value;
    }
}
