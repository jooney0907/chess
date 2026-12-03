package server;

import dataaccess.DataAccess;
import com.google.gson.Gson;
import io.javalin.websocket.WsMessageContext;
import websocket.commands.UserGameCommand;
import dataaccess.DataAccessException;
import model.AuthData;

public class WebSocketHandler {

    private final DataAccess da;

    public WebSocketHandler(DataAccess da) {
        this.da = da;
    }
    public void onMessage(WsMessageContext ctx) {
        var command = new Gson().fromJson(
                ctx.message(), UserGameCommand.class);
        switch (command.getCommandType()) {
            case CONNECT -> connect(command, ctx);
            case MAKE_MOVE -> {}
            case LEAVE -> {}
            case RESIGN -> {}
        }

    }
    private void connect(UserGameCommand command, WsMessageContext ctx) {
        try {
            AuthData auth = da.getAuth(command.getAuthToken());
            if (auth == null) {
                System.out.println("Please log in again before joining a game.");
                return;
            }
            System.out.println("Authenticated: " + auth.username());
        } catch (DataAccessException e) {
            System.out.println("Unable to connect to the game.");
        }
    }

}
