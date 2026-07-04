package ru.open.cu.student.server;

import ru.open.cu.student.net.ProtocolConstants;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicLong;

public final class SqlServer {
    private final int port;
    private final RequestHandler handler;
    private final AtomicLong sessionSeq = new AtomicLong(1);

    public SqlServer(int port, RequestHandler handler) {
        this.port = port;
        this.handler = handler;
    }

    public void start() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket()) {
            serverSocket.bind(new InetSocketAddress("127.0.0.1", port));
            while (true) {
                Socket socket = serverSocket.accept();
                long sessionId = sessionSeq.getAndIncrement();
                Thread thread = new Thread(new ClientSession(sessionId, socket, handler),
                        "sql-session-" + sessionId);
                thread.start();
            }
        }
    }

    public static void main(String[] args) throws IOException {
        int port = ProtocolConstants.DEFAULT_PORT;
        if (args != null && args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        SqlServer server = new SqlServer(port, new SqlRequestHandler());
        server.start();
    }
}
