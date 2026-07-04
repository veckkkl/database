package ru.open.cu.student.catalog.model;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public class ColumnDefinition {
    private static final int VERSION = 1;

    private final int oid;
    private final int tableOid;
    private final int typeOid;
    private final String name;
    private final int position;

    public ColumnDefinition(int oid, int tableOid, int typeOid, String name, int position) {
        this.oid = oid;
        this.tableOid = tableOid;
        this.typeOid = typeOid;
        this.name = Objects.requireNonNull(name, "name");
        this.position = position;
    }

    public ColumnDefinition(int typeOid, String name, int position) {
        oid = 0;
        tableOid = 0;
        this.typeOid = typeOid;
        this.name = Objects.requireNonNull(name, "name");
        this.position = position;
    }

    public int getOid() {
        return oid;
    }

    public int getTableOid() {
        return tableOid;
    }

    public int getTypeOid() {
        return typeOid;
    }

    public String getName() {
        return name;
    }

    public int getPosition() {
        return position;
    }

    public byte[] toBytes() {
        byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = ByteBuffer.allocate(4 + 4 + 4 + 4 + 4 + 4 + nameBytes.length);
        buffer.putInt(VERSION);
        buffer.putInt(oid);
        buffer.putInt(tableOid);
        buffer.putInt(typeOid);
        buffer.putInt(position);
        buffer.putInt(nameBytes.length);
        buffer.put(nameBytes);
        return buffer.array();
    }

    public static ColumnDefinition fromBytes(byte[] bytes) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        int version = buffer.getInt();
        if (version != VERSION) {
            throw new IllegalArgumentException("Unsupported ColumnDefinition version: " + version);
        }
        int oid = buffer.getInt();
        int tableOid = buffer.getInt();
        int typeOid = buffer.getInt();
        int position = buffer.getInt();
        int nameLen = buffer.getInt();
        if (nameLen < 0 || nameLen > buffer.remaining()) {
            throw new IllegalArgumentException("Invalid ColumnDefinition name length: " + nameLen);
        }
        byte[] nameBytes = new byte[nameLen];
        buffer.get(nameBytes);
        return new ColumnDefinition(oid, tableOid, typeOid, new String(nameBytes, StandardCharsets.UTF_8), position);
    }
}
