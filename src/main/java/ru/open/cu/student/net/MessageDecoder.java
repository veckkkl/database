package ru.open.cu.student.net;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public final class MessageDecoder {
    private static final int MAX_FRAME_SIZE = 10 * 1024 * 1024;

    private MessageDecoder() {
    }

    public static Request readRequest(InputStream in) throws IOException {
        int length = readLength(in);
        if (length < 0) {
            return null;
        }
        if (length < 1) {
            throw new IOException("Invalid request frame length: " + length);
        }
        byte[] body = readBody(in, length);
        byte type = body[0];
        String payload = new String(body, 1, body.length - 1, StandardCharsets.UTF_8);
        return new Request(type, payload);
    }

    public static Response readResponse(InputStream in) throws IOException {
        int length = readLength(in);
        if (length < 0) {
            return null;
        }
        if (length < 2) {
            throw new IOException("Invalid response frame length: " + length);
        }
        byte[] body = readBody(in, length);
        byte status = body[0];
        byte type = body[1];
        String payload = new String(body, 2, body.length - 2, StandardCharsets.UTF_8);
        return new Response(status, type, payload);
    }

    private static int readLength(InputStream in) throws IOException {
        byte[] header = new byte[4];
        int read = readFully(in, header, 0, header.length);
        if (read < 0) {
            return -1;
        }
        int length = ByteBuffer.wrap(header).getInt();
        if (length < 0 || length > MAX_FRAME_SIZE) {
            throw new IOException("Frame length out of bounds: " + length);
        }
        return length;
    }

    private static byte[] readBody(InputStream in, int length) throws IOException {
        byte[] body = new byte[length];
        int read = readFully(in, body, 0, body.length);
        if (read < 0) {
            throw new EOFException("Unexpected end of stream while reading frame body");
        }
        return body;
    }

    private static int readFully(InputStream in, byte[] buf, int offset, int length) throws IOException {
        int total = 0;
        while (total < length) {
            int r = in.read(buf, offset + total, length - total);
            if (r == -1) {
                if (total == 0) {
                    return -1;
                }
                throw new EOFException("Unexpected end of stream");
            }
            total += r;
        }
        return total;
    }
}
