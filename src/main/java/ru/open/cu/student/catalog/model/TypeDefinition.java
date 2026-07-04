package ru.open.cu.student.catalog.model;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public class TypeDefinition {
    private static final int VERSION = 1;

    private final int oid;
    private final String name;

    public TypeDefinition(int oid, String name) {
        this.oid = oid;
        this.name = name;
    }

    public int getOid() {
        return oid;
    }

    public String getName() {
        return name;
    }

    public byte[] toBytes() {
        byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = ByteBuffer.allocate(4 + 4 + 4 + nameBytes.length);
        buffer.putInt(VERSION);
        buffer.putInt(oid);
        buffer.putInt(nameBytes.length);
        buffer.put(nameBytes);
        return buffer.array();
    }

    public static TypeDefinition fromBytes(byte[] bytes) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        int version = buffer.getInt();
        if (version != VERSION) {
            throw new IllegalArgumentException("Unsupported TypeDefinition version: " + version);
        }
        int oid = buffer.getInt();
        int nameLen = buffer.getInt();
        if (nameLen < 0 || nameLen > buffer.remaining()) {
            throw new IllegalArgumentException("Invalid TypeDefinition name length: " + nameLen);
        }
        byte[] nameBytes = new byte[nameLen];
        buffer.get(nameBytes);
        return new TypeDefinition(oid, new String(nameBytes, StandardCharsets.UTF_8));
    }
}
