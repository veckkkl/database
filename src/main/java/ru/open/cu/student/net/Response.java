package ru.open.cu.student.net;

import java.util.Objects;

public final class Response {
    private final byte status;
    private final byte type;
    private final String payload;

    public Response(byte status, byte type, String payload) {
        this.status = status;
        this.type = type;
        this.payload = payload == null ? "" : payload;
    }

    public static Response ok(byte type, String payload) {
        return new Response(ProtocolConstants.STATUS_OK, type, payload);
    }

    public static Response error(byte type, String payload) {
        return new Response(ProtocolConstants.STATUS_ERROR, type, payload);
    }

    public byte getStatus() {
        return status;
    }

    public byte getType() {
        return type;
    }

    public String getPayload() {
        return payload;
    }

    @Override
    public String toString() {
        return "Response{status=" + status + ", type=" + type + ", payloadLength=" + payload.length() + "}";
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof Response)) return false;
        Response that = (Response) other;
        return status == that.status && type == that.type && Objects.equals(payload, that.payload);
    }

    @Override
    public int hashCode() {
        return Objects.hash(status, type, payload);
    }
}
