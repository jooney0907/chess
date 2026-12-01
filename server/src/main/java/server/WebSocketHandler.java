package server;

import com.google.gson.Gson;
import io.javalin.websocket.WsMessageContext;
import websocket.commands.UserGameCommand;

public class WebSocketHandler {

    public void onMessage(WsMessageContext ctx) {
        var command = new Gson().fromJson(
                ctx.message(), UserGameCommand.class);
        switch (command.getCommandType()) {
            case CONNECT -> System.out.println("CONNECT received");
            case MAKE_MOVE -> {}
            case LEAVE -> {}
            case RESIGN -> {}
        }

    }

}
