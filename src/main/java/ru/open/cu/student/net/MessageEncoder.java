package ru.open.cu.student.net;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public final class MessageEncoder {
    private MessageEncoder() {
    }

    public static void writeRequest(OutputStream out, Request request) throws IOException {
        if (request == null) {
            throw new IllegalArgumentException("request is null");
        }
        byte[] payload = request.getPayload().getBytes(StandardCharsets.UTF_8);
        int length = 1 + payload.length;
        ByteBuffer header = ByteBuffer.allocate(4);
        header.putInt(length);
        out.write(header.array());
        out.write(request.getType());
        out.write(payload);
        out.flush();
    }

    public static void writeResponse(OutputStream out, Response response) throws IOException {
        if (response == null) {
            throw new IllegalArgumentException("response is null");
        }
        byte[] payload = response.getPayload().getBytes(StandardCharsets.UTF_8);
        int length = 2 + payload.length;
        ByteBuffer header = ByteBuffer.allocate(4);
        header.putInt(length);
        out.write(header.array());
        out.write(response.getStatus());
        out.write(response.getType());
        out.write(payload);
        out.flush();
    }
}
