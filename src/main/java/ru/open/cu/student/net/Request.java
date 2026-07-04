package ru.open.cu.student.net;

import java.util.Objects;

public final class Request {
    private final byte type;
    private final String payload;

    public Request(byte type, String payload) {
        this.type = type;
        this.payload = payload == null ? "" : payload;
    }

    public byte getType() {
        return type;
    }

    public String getPayload() {
        return payload;
    }

    @Override
    public String toString() {
        return "Request{type=" + type + ", payloadLength=" + payload.length() + "}";
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof Request)) return false;
        Request that = (Request) other;
        return type == that.type && Objects.equals(payload, that.payload);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, payload);
    }
}
