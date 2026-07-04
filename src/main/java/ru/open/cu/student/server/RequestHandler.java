package ru.open.cu.student.server;

import ru.open.cu.student.net.Request;
import ru.open.cu.student.net.Response;

public interface RequestHandler {
    Response handle(Request request, RequestContext context);
}
