package ru.open.cu.student.catalog.model;

public class TypeDefinition {
    private final int oid;
    private final String name;
    public TypeDefinition(int oid, String name) { this.oid = oid; this.name = name; }
    public int getOid() { return oid; }
    public String getName() { return name; }
    public byte[] toBytes() { return new byte[0]; }
    public static TypeDefinition fromBytes(byte[] bytes) { return new TypeDefinition(0, "dummy"); }
}

