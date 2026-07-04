package ru.open.cu.student.net;

public final class ProtocolConstants {
    public static final int DEFAULT_PORT = 54321;

    public static final byte REQUEST_TYPE_SQL = 1;

    public static final byte STATUS_OK = 0;
    public static final byte STATUS_ERROR = 1;

    public static final byte RESPONSE_TYPE_RESULTSET = 1;
    public static final byte RESPONSE_TYPE_ACK = 2;

    private ProtocolConstants() {
    }
}
