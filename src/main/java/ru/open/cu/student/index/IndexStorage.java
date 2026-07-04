package ru.open.cu.student.index;

import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.IndexDefinition;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

class IndexStorage {
    record IndexEntry(Comparable<?> key, TID tid) {}

    private final Path baseDir;

    IndexStorage(Path baseDir) {
        this.baseDir = baseDir;
    }

    List<IndexEntry> readAll(IndexDefinition definition, ColumnDefinition column) {
        Path path = resolve(definition);
        if (!Files.exists(path)) {
            return List.of();
        }
        int typeOid = column.getTypeOid();
        List<IndexEntry> entries = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            while (true) {
                int storedType = in.readInt();
                Object key = readKey(in, storedType);
                int pageId = in.readInt();
                short slotId = in.readShort();
                if (storedType != typeOid) {
                    throw new IllegalArgumentException("Index key type mismatch: " + storedType + " vs " + typeOid);
                }
                entries.add(new IndexEntry((Comparable<?>) key, new TID(pageId, slotId)));
            }
        } catch (EOFException eof) {
            return entries;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read index file: " + path, e);
        }
    }

    void append(IndexDefinition definition, ColumnDefinition column, Comparable<?> key, TID tid) {
        Path path = resolve(definition);
        ensureParent();
        int typeOid = column.getTypeOid();
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(
                Files.newOutputStream(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND)
        ))) {
            out.writeInt(typeOid);
            writeKey(out, typeOid, key);
            out.writeInt(tid.pageId());
            out.writeShort(tid.slotId());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to append index file: " + path, e);
        }
    }

    DataOutputStream openWriter(IndexDefinition definition) {
        Path path = resolve(definition);
        ensureParent();
        try {
            return new DataOutputStream(new BufferedOutputStream(
                    Files.newOutputStream(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)
            ));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to open index file: " + path, e);
        }
    }

    boolean exists(IndexDefinition definition) {
        return Files.exists(resolve(definition));
    }

    private Path resolve(IndexDefinition definition) {
        return baseDir.resolve(definition.getFileNode());
    }

    private void ensureParent() {
        try {
            Files.createDirectories(baseDir);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create index directory: " + baseDir, e);
        }
    }

    private void writeKey(DataOutputStream out, int typeOid, Comparable<?> key) throws IOException {
        if (typeOid == 1) {
            if (!(key instanceof Number)) {
                throw new IllegalArgumentException("Expected numeric key for INT64 index");
            }
            out.writeLong(((Number) key).longValue());
            return;
        }
        if (typeOid == 2) {
            if (!(key instanceof String)) {
                throw new IllegalArgumentException("Expected string key for VARCHAR index");
            }
            byte[] bytes = ((String) key).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            out.writeInt(bytes.length);
            out.write(bytes);
            return;
        }
        throw new IllegalArgumentException("Unsupported type oid for index: " + typeOid);
    }

    private Object readKey(DataInputStream in, int typeOid) throws IOException {
        if (typeOid == 1) {
            return in.readLong();
        }
        if (typeOid == 2) {
            int length = in.readInt();
            if (length < 0) {
                throw new IllegalArgumentException("Invalid VARCHAR length: " + length);
            }
            byte[] bytes = new byte[length];
            in.readFully(bytes);
            return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        }
        throw new IllegalArgumentException("Unsupported type oid for index: " + typeOid);
    }
}
