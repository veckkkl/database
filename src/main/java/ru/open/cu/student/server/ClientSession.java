package ru.open.cu.student.server;

import ru.open.cu.student.net.MessageDecoder;
import ru.open.cu.student.net.MessageEncoder;
import ru.open.cu.student.net.ProtocolConstants;
import ru.open.cu.student.net.Request;
import ru.open.cu.student.net.Response;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;

public final class ClientSession implements Runnable {
    private final long sessionId;
    private final Socket socket;
    private final RequestHandler handler;

    public ClientSession(long sessionId, Socket socket, RequestHandler handler) {
        if (socket == null) {
            throw new IllegalArgumentException("socket is null");
        }
        if (handler == null) {
            throw new IllegalArgumentException("handler is null");
        }
        this.sessionId = sessionId;
        this.socket = socket;
        this.handler = handler;
    }

    @Override
    public void run() {
        try (Socket sessionSocket = socket;
             InputStream in = sessionSocket.getInputStream();
             OutputStream out = sessionSocket.getOutputStream()) {

            while (true) {
                Request request;
                try {
                    request = MessageDecoder.readRequest(in);
                } catch (IOException e) {
                    Response error = Response.error(ProtocolConstants.RESPONSE_TYPE_ACK,
                            errorPayload("SERVER", "Bad request frame: " + e.getMessage()));
                    try {
                        MessageEncoder.writeResponse(out, error);
                    } catch (IOException ignored) {
                    }
                    break;
                }

                if (request == null) {
                    break;
                }

                Response response;
                try {
                    RequestContext context = new RequestContext(
                            sessionId,
                            sessionSocket.getRemoteSocketAddress() == null ? "" : sessionSocket.getRemoteSocketAddress().toString()
                    );
                    response = handler.handle(request, context);
                } catch (Exception e) {
                    response = Response.error(ProtocolConstants.RESPONSE_TYPE_ACK,
                            errorPayload("SERVER", "Handler error: " + e.getMessage()));
                }

                try {
                    MessageEncoder.writeResponse(out, response);
                } catch (IOException e) {
                    break;
                }
            }
        } catch (IOException e) {
            // Connection closed or failed; nothing to do here for scaffolding.
        }
    }

    public long getSessionId() {
        return sessionId;
    }

    private String errorPayload(String stage, String message) {
        return "{\"stage\":\"" + escape(stage) + "\",\"message\":\"" + escape(message) + "\"}";
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
