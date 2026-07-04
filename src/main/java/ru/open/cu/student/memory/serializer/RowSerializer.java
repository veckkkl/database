package ru.open.cu.student.memory.serializer;

import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.memory.page.HeapPage;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class RowSerializer {

    public byte[] serialize(List<ColumnDefinition> columns, List<Object> values) {
        if (columns.size() != values.size()) {
            throw new IllegalArgumentException("Values count does not match columns");
        }
        ByteBuffer buffer = ByteBuffer.allocate(HeapPage.PAGE_SIZE);
        for (int i = 0; i < columns.size(); i++) {
            ColumnDefinition column = columns.get(i);
            Object value = values.get(i);
            writeValue(buffer, column, value);
        }
        buffer.flip();
        byte[] result = new byte[buffer.limit()];
        buffer.get(result);
        return result;
    }

    public List<Object> deserialize(byte[] data, List<ColumnDefinition> columns) {
        List<Object> row = new ArrayList<>();
        ByteBuffer buffer = ByteBuffer.wrap(data);
        for (ColumnDefinition column : columns) {
            row.add(readValue(buffer, column));
        }
        return row;
    }

    private void writeValue(ByteBuffer buffer, ColumnDefinition column, Object value) {
        int typeOid = column.getTypeOid();
        if (typeOid == 1) {
            if (!(value instanceof Long)) {
                throw new IllegalArgumentException("Column '" + column.getName() + "' expects INT64");
            }
            buffer.putLong((Long) value);
            return;
        }
        if (typeOid == 2) {
            if (!(value instanceof String)) {
                throw new IllegalArgumentException("Column '" + column.getName() + "' expects VARCHAR");
            }
            byte[] bytes = ((String) value).getBytes(StandardCharsets.UTF_8);
            buffer.putInt(bytes.length);
            buffer.put(bytes);
            return;
        }
        throw new IllegalArgumentException("Unsupported type oid: " + typeOid);
    }

    private Object readValue(ByteBuffer buffer, ColumnDefinition column) {
        int typeOid = column.getTypeOid();
        if (typeOid == 1) {
            return buffer.getLong();
        }
        if (typeOid == 2) {
            int length = buffer.getInt();
            if (length < 0 || length > buffer.remaining()) {
                throw new IllegalArgumentException("Invalid VARCHAR length: " + length);
            }
            byte[] bytes = new byte[length];
            buffer.get(bytes);
            return new String(bytes, StandardCharsets.UTF_8);
        }
        throw new IllegalArgumentException("Unsupported type oid: " + typeOid);
    }
}
