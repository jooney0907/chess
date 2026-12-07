package server.websocket;

import dataaccess.DataAccess;
import com.google.gson.Gson;
import io.javalin.websocket.WsMessageContext;
import websocket.commands.UserGameCommand;
import dataaccess.DataAccessException;
import model.AuthData;
import model.GameData;
import websocket.messages.*;
import java.io.IOException;
import websocket.commands.MakeMoveCommand;

public class WebSocketHandler {

    private final DataAccess da;
    private final ConnectionManager connections = new ConnectionManager();
    public WebSocketHandler(DataAccess da) {
        this.da = da;
    }
    public void onMessage(WsMessageContext ctx) {
        var command = new Gson().fromJson(
                ctx.message(), UserGameCommand.class);
        switch (command.getCommandType()) {
            case CONNECT -> connect(command, ctx);
            case MAKE_MOVE -> makeMove(
                    new Gson().fromJson(ctx.message(), MakeMoveCommand.class), ctx);
            case LEAVE -> {}
            case RESIGN -> {}
        }

    }
    private void connect(UserGameCommand command, WsMessageContext ctx) {
        try {
            AuthData auth = da.getAuth(command.getAuthToken());
            if (auth == null) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: Please log in again before joining a game.")));
                return;
            }

            GameData game = da.getGame(command.getGameID());
            if(game==null){
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: This game does not exist.")));
                return;
            }
            connections.connect(command.getGameID(), ctx);
            ctx.send(new Gson().toJson(
                    new LoadGameMessage(game.game())));
            String message;
            if (auth.username().equals(game.whiteUsername())) {
                message = auth.username() + " joined as WHITE.";
            } else if (auth.username().equals(game.blackUsername())) {
                message = auth.username() + " joined as BLACK.";
            } else {
                message = auth.username() + " joined as an observer.";
            }
            connections.sendNotification(ctx, command.getGameID(),
                    new NotificationMessage(message));
        } catch (DataAccessException | IOException e) {
            ctx.send(new Gson().toJson(
                    new ErrorMessage("Error: Unable to connect to the game.")));
        }
    }
    private void makeMove(MakeMoveCommand command, WsMessageContext ctx) {

    }

}
