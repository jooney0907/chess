package server.websocket;

import com.google.gson.GsonBuilder;
import io.javalin.websocket.WsMessageContext;
import org.eclipse.jetty.websocket.api.Session;
import com.google.gson.Gson;
import websocket.messages.NotificationMessage;
import java.io.IOException;
import websocket.messages.LoadGameMessage;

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
    public void sendNotification(WsMessageContext ctx, Integer gameID,
                                 NotificationMessage message) throws IOException {
        String msg = new Gson().toJson(message);
        for (var c : connections.entrySet()) {
            if (c.getValue().equals(gameID)) {
                if (c.getKey().isOpen()) {
                    if (!c.getKey().equals(ctx.session)) {
                        c.getKey().getRemote().sendString(msg);
                    }
                }
            }
        }
    }

    public void sendNotificationAll(Integer gameID,
                                    NotificationMessage message) throws IOException {
        String msg = new Gson().toJson(message);

        for (var c : connections.entrySet()) {
            if (c.getValue().equals(gameID)) {
                if (c.getKey().isOpen()) {
                    c.getKey().getRemote().sendString(msg);
                }
            }
        }
    }
    public void sendGame(Integer gameID, LoadGameMessage message) throws IOException {
        String msg = new GsonBuilder().serializeNulls().create().toJson(message);

        for (var c : connections.entrySet()) {
            if (c.getValue().equals(gameID)) {
                if (c.getKey().isOpen()) {
                    c.getKey().getRemote().sendString(msg);
                }
            }
        }
    }
}