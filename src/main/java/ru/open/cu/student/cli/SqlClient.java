package ru.open.cu.student.cli;

import ru.open.cu.student.net.MessageDecoder;
import ru.open.cu.student.net.MessageEncoder;
import ru.open.cu.student.net.ProtocolConstants;
import ru.open.cu.student.net.Request;
import ru.open.cu.student.net.Response;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public final class SqlClient {

    public static void main(String[] args) throws IOException {
        String host = "127.0.0.1";
        int port = ProtocolConstants.DEFAULT_PORT;
        if (args != null) {
            if (args.length > 0 && !args[0].isBlank()) {
                host = args[0];
            }
            if (args.length > 1 && !args[1].isBlank()) {
                port = Integer.parseInt(args[1]);
            }
        }

        try (Socket socket = new Socket(host, port);
             InputStream in = socket.getInputStream();
             OutputStream out = socket.getOutputStream();
             BufferedReader console = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {

            BlockingQueue<Response> responses = new LinkedBlockingQueue<>();
            AtomicBoolean shutdownRequested = new AtomicBoolean(false);
            AtomicBoolean running = new AtomicBoolean(true);

            Thread reader = new Thread(() -> {
                while (running.get()) {
                    try {
                        Response response = MessageDecoder.readResponse(in);
                        if (response == null) {
                            if (!shutdownRequested.get()) {
                                System.out.println("ERROR: disconnected");
                                System.exit(0);
                            }
                            return;
                        }
                        responses.put(response);
                    } catch (IOException e) {
                        if (!shutdownRequested.get()) {
                            System.out.println("ERROR: connection lost while reading response");
                            System.exit(0);
                        }
                        return;
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }, "sql-client-reader");
            reader.setDaemon(true);
            reader.start();

            System.out.print("> ");
            String line;
            while ((line = console.readLine()) != null) {
                String sql = line.trim();
                if (sql.isEmpty()) {
                    System.out.print("> ");
                    continue;
                }
                if ("exit".equalsIgnoreCase(sql) || "quit".equalsIgnoreCase(sql)) {
                    shutdownRequested.set(true);
                    break;
                }

                Request request = new Request(ProtocolConstants.REQUEST_TYPE_SQL, sql);
                try {
                    MessageEncoder.writeRequest(out, request);
                } catch (IOException e) {
                    System.out.println("ERROR: connection lost while sending request");
                    shutdownRequested.set(true);
                    break;
                }

                Response response;
                try {
                    response = responses.take();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }

                if (response.getStatus() == ProtocolConstants.STATUS_OK) {
                    if (response.getType() == ProtocolConstants.RESPONSE_TYPE_RESULTSET) {
                        printResultSet(response.getPayload());
                    } else {
                        System.out.println(response.getPayload());
                    }
                } else {
                    System.out.println("ERROR: " + response.getPayload());
                }

                System.out.print("> ");
            }
            running.set(false);
        } catch (IOException e) {
            System.out.println("ERROR: cannot connect to server at " + host + ":" + port);
        }
    }

    private static void printResultSet(String payload) {
        if (payload == null) {
            System.out.println("");
            return;
        }
        String trimmed = payload.trim();
        if (trimmed.equals("[]")) {
            System.out.println("[]");
            return;
        }
        java.util.List<String> rows = splitTopLevelRows(trimmed);
        if (rows.isEmpty()) {
            System.out.println(addSpaces(trimmed));
            return;
        }
        for (String row : rows) {
            System.out.println(addSpaces(row));
        }
    }

    private static String addSpaces(String payload) {
        StringBuilder sb = new StringBuilder(payload.length() + 8);
        boolean inString = false;
        boolean escaped = false;
        for (int i = 0; i < payload.length(); i++) {
            char c = payload.charAt(i);
            if (escaped) {
                sb.append(c);
                escaped = false;
                continue;
            }
            if (c == '\\' && inString) {
                sb.append(c);
                escaped = true;
                continue;
            }
            if (c == '"') {
                inString = !inString;
                sb.append(c);
                continue;
            }
            if (c == ',' && !inString) {
                sb.append(c);
                if (i + 1 < payload.length()) {
                    char next = payload.charAt(i + 1);
                    if (next != ' ' && next != '\n' && next != '\r' && next != '\t') {
                        sb.append(' ');
                    }
                } else {
                    sb.append(' ');
                }
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static java.util.List<String> splitTopLevelRows(String payload) {
        java.util.List<String> rows = new java.util.ArrayList<>();
        String trimmed = payload == null ? "" : payload.trim();
        if (trimmed.isEmpty()) {
            return rows;
        }
        if (!(trimmed.startsWith("[") && trimmed.endsWith("]"))) {
            rows.add(trimmed);
            return rows;
        }
        String inner = trimmed.substring(1, trimmed.length() - 1).trim();
        if (inner.isEmpty()) {
            return rows;
        }
        StringBuilder current = new StringBuilder();
        boolean inString = false;
        boolean escaped = false;
        int depth = 0;
        for (int i = 0; i < inner.length(); i++) {
            char c = inner.charAt(i);
            if (escaped) {
                current.append(c);
                escaped = false;
                continue;
            }
            if (c == '\\' && inString) {
                current.append(c);
                escaped = true;
                continue;
            }
            if (c == '"') {
                inString = !inString;
                current.append(c);
                continue;
            }
            if (!inString) {
                if (c == '[') {
                    depth++;
                } else if (c == ']') {
                    depth--;
                } else if (c == ',' && depth == 0) {
                    String row = current.toString().trim();
                    if (!row.isEmpty()) {
                        rows.add(row);
                    }
                    current.setLength(0);
                    continue;
                }
            }
            current.append(c);
        }
        String row = current.toString().trim();
        if (!row.isEmpty()) {
            rows.add(row);
        }
        return rows;
    }
}
