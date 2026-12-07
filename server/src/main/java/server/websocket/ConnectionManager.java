package server.websocket;

import io.javalin.websocket.WsMessageContext;
import org.eclipse.jetty.websocket.api.Session;

import java.util.concurrent.ConcurrentHashMap;

public class ConnectionManager {
    private final ConcurrentHashMap<Session, Integer> connections
            = new ConcurrentHashMap<>();

    public void connect(Integer gameID, WsMessageContext ctx) {
        connections.put(ctx.session, gameID);
    }

    public void close(Session session) {
        connections.remove(session);
    }
}