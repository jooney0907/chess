package server;

import dataaccess.DataAccess;
import com.google.gson.Gson;
import io.javalin.websocket.WsMessageContext;
import websocket.commands.UserGameCommand;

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
        System.out.println("CONNECT received");
    }

}
