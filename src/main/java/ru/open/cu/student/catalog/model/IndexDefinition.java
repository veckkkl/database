package ru.open.cu.student.catalog.model;

import ru.open.cu.student.index.IndexType;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public class IndexDefinition {
    private static final int VERSION = 1;

    private final int oid;
    private final String indexName;
    private final String tableName;
    private final String columnName;
    private final IndexType indexType;
    private final String fileNode;

    public IndexDefinition(int oid,
                           String indexName,
                           String tableName,
                           String columnName,
                           IndexType indexType,
                           String fileNode) {
        this.oid = oid;
        this.indexName = Objects.requireNonNull(indexName, "indexName");
        this.tableName = Objects.requireNonNull(tableName, "tableName");
        this.columnName = Objects.requireNonNull(columnName, "columnName");
        this.indexType = Objects.requireNonNull(indexType, "indexType");
        this.fileNode = Objects.requireNonNull(fileNode, "fileNode");
    }

    public int getOid() {
        return oid;
    }

    public String getIndexName() {
        return indexName;
    }

    public String getTableName() {
        return tableName;
    }

    public String getColumnName() {
        return columnName;
    }

    public IndexType getIndexType() {
        return indexType;
    }

    public String getFileNode() {
        return fileNode;
    }

    public byte[] toBytes() {
        byte[] indexBytes = indexName.getBytes(StandardCharsets.UTF_8);
        byte[] tableBytes = tableName.getBytes(StandardCharsets.UTF_8);
        byte[] columnBytes = columnName.getBytes(StandardCharsets.UTF_8);
        byte[] fileBytes = fileNode.getBytes(StandardCharsets.UTF_8);
        byte[] typeBytes = indexType.name().getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = ByteBuffer.allocate(
                4 + 4 +
                        4 + indexBytes.length +
                        4 + tableBytes.length +
                        4 + columnBytes.length +
                        4 + typeBytes.length +
                        4 + fileBytes.length
        );
        buffer.putInt(VERSION);
        buffer.putInt(oid);
        writeString(buffer, indexBytes);
        writeString(buffer, tableBytes);
        writeString(buffer, columnBytes);
        writeString(buffer, typeBytes);
        writeString(buffer, fileBytes);
        return buffer.array();
    }

    public static IndexDefinition fromBytes(byte[] bytes) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        int version = buffer.getInt();
        if (version != VERSION) {
            throw new IllegalArgumentException("Unsupported IndexDefinition version: " + version);
        }
        int oid = buffer.getInt();
        String indexName = readString(buffer, "indexName");
        String tableName = readString(buffer, "tableName");
        String columnName = readString(buffer, "columnName");
        String typeName = readString(buffer, "indexType");
        String fileNode = readString(buffer, "fileNode");
        IndexType indexType = IndexType.valueOf(typeName);
        return new IndexDefinition(oid, indexName, tableName, columnName, indexType, fileNode);
    }

    private static void writeString(ByteBuffer buffer, byte[] data) {
        buffer.putInt(data.length);
        buffer.put(data);
    }

    private static String readString(ByteBuffer buffer, String label) {
        int length = buffer.getInt();
        if (length < 0 || length > buffer.remaining()) {
            throw new IllegalArgumentException("Invalid IndexDefinition " + label + " length: " + length);
        }
        byte[] data = new byte[length];
        buffer.get(data);
        return new String(data, StandardCharsets.UTF_8);
    }
}
