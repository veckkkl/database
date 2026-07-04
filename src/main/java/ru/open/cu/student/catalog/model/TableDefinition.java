package ru.open.cu.student.catalog.model;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class TableDefinition {
    private static final int VERSION = 1;

    private final int oid;
    private final String name;
    private final String type;
    private final String fileNode;
    private int pagesCount;
    private final List<ColumnDefinition> columns = new ArrayList<>();

    public TableDefinition(int oid, String name, String type, String fileNode, int pagesCount) {
        this.oid = oid;
        this.name = Objects.requireNonNull(name, "name");
        this.type = Objects.requireNonNull(type, "type");
        this.fileNode = Objects.requireNonNull(fileNode, "fileNode");
        this.pagesCount = pagesCount;
    }

    private TableDefinition(int oid, String name, String type, String fileNode, int pagesCount, List<ColumnDefinition> columns) {
        this(oid, name, type, fileNode, pagesCount);
        this.columns.addAll(columns);
    }

    public int getOid() {
        return oid;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public String getFileNode() {
        return fileNode;
    }

    public int getPagesCount() {
        return pagesCount;
    }

    public void setPagesCount(int pagesCount) {
        this.pagesCount = pagesCount;
    }

    public List<ColumnDefinition> getColumns() {
        return Collections.unmodifiableList(columns);
    }

    public void setColumns(List<ColumnDefinition> columnDefinitions) {
        columns.clear();
        columns.addAll(columnDefinitions);
    }

    public byte[] toBytes() {
        byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
        byte[] typeBytes = type.getBytes(StandardCharsets.UTF_8);
        byte[] fileBytes = fileNode.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = ByteBuffer.allocate(
                4 + 4 + 4 + 4 + nameBytes.length + 4 + typeBytes.length + 4 + fileBytes.length
        );
        buffer.putInt(VERSION);
        buffer.putInt(oid);
        buffer.putInt(pagesCount);
        buffer.putInt(nameBytes.length);
        buffer.put(nameBytes);
        buffer.putInt(typeBytes.length);
        buffer.put(typeBytes);
        buffer.putInt(fileBytes.length);
        buffer.put(fileBytes);
        return buffer.array();
    }

    public static TableDefinition fromBytes(byte[] bytes) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        int version = buffer.getInt();
        if (version != VERSION) {
            throw new IllegalArgumentException("Unsupported TableDefinition version: " + version);
        }
        int oid = buffer.getInt();
        int pagesCount = buffer.getInt();
        String name = readString(buffer, "name");
        String type = readString(buffer, "type");
        String fileNode = readString(buffer, "fileNode");
        return new TableDefinition(oid, name, type, fileNode, pagesCount);
    }

    private static String readString(ByteBuffer buffer, String label) {
        int length = buffer.getInt();
        if (length < 0 || length > buffer.remaining()) {
            throw new IllegalArgumentException("Invalid TableDefinition " + label + " length: " + length);
        }
        byte[] data = new byte[length];
        buffer.get(data);
        return new String(data, StandardCharsets.UTF_8);
    }
}
