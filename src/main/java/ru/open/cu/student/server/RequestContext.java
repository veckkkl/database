package ru.open.cu.student.server;

public final class RequestContext {
    private final long sessionId;
    private final String connectionId;

    public RequestContext(long sessionId, String connectionId) {
        this.sessionId = sessionId;
        this.connectionId = connectionId;
    }

    public long getSessionId() {
        return sessionId;
    }

    public String getConnectionId() {
        return connectionId;
    }
}
