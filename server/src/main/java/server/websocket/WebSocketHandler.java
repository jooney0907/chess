package server.websocket;

import chess.ChessMove;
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
import chess.ChessGame;
import chess.InvalidMoveException;
import io.javalin.websocket.WsCloseContext;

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
            case LEAVE -> leave(command, ctx);
            case RESIGN -> resign(command, ctx);
        }

    }

    public void onClose(WsCloseContext ctx) {
        connections.close(ctx.session);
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
        try {
            AuthData auth = da.getAuth(command.getAuthToken());
            if (auth == null) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: Please log in again.")));
                return;
            }
            GameData game = da.getGame(command.getGameID());
            if (game == null) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: This game does not exist.")));
                return;
            }
            ChessGame.TeamColor color;
            if (auth.username().equals(game.whiteUsername())) {
                color = ChessGame.TeamColor.WHITE;
            } else if (auth.username().equals(game.blackUsername())) {
                color = ChessGame.TeamColor.BLACK;
            } else {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: Observers cannot make moves.")));
                return;
            }
            ChessGame.TeamColor turn = game.game().getTeamTurn();
            if (turn == null ||
                    game.game().isInCheckmate(turn) ||
                    game.game().isInStalemate(turn)) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: The game is already over.")));
                return;
            }
            if (game.game().getTeamTurn() != color) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: It is not your turn.")));
                return;
            }
            game.game().makeMove(command.getChessMove());
            da.updateGame(game);
            connections.sendGame(command.getGameID(),
                    new LoadGameMessage(game.game()));
            ChessMove move = command.getChessMove();
            String start = toChessNotation(
                    move.getStartPosition().getRow(),
                    move.getStartPosition().getColumn());
            String end = toChessNotation(
                    move.getEndPosition().getRow(),
                    move.getEndPosition().getColumn());
            String message = auth.username() + " moved from " + start + " to " + end;
            connections.sendNotification(ctx, command.getGameID(),
                    new NotificationMessage(message));
            ChessGame.TeamColor nextTurn = game.game().getTeamTurn();
            String nextPlayer;
            if (nextTurn == ChessGame.TeamColor.WHITE) {
                nextPlayer = game.whiteUsername();
            } else {
                nextPlayer = game.blackUsername();
            }

            if (game.game().isInCheckmate(nextTurn)) {
                connections.sendNotificationAll(command.getGameID(),
                        new NotificationMessage(nextPlayer + " is in checkmate."));
            } else if (game.game().isInStalemate(nextTurn)) {
                connections.sendNotificationAll(command.getGameID(),
                        new NotificationMessage("The game ended in stalemate."));
            } else if (game.game().isInCheck(nextTurn)) {
                connections.sendNotificationAll(command.getGameID(),
                        new NotificationMessage(nextPlayer + " is in check."));
            }
        } catch (InvalidMoveException e) {
            ctx.send(new Gson().toJson(
                    new ErrorMessage("Error: That move is not valid.")));
        } catch (DataAccessException | IOException e) {
            ctx.send(new Gson().toJson(
                    new ErrorMessage("Error: Unable to make move.")));
        }
    }
    private void leave(UserGameCommand command, WsMessageContext ctx) {
        try {
            AuthData auth = da.getAuth(command.getAuthToken());
            if (auth == null) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: Please log in again.")));
                return;
            }
            GameData game = da.getGame(command.getGameID());
            if (game == null) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: This game does not exist.")));
                return;
            }
            if (auth.username().equals(game.whiteUsername())) {
                da.updateGame(new GameData(
                        game.gameID(),
                        null,
                        game.blackUsername(),
                        game.gameName(),
                        game.game()));
            } else if (auth.username().equals(game.blackUsername())) {
                da.updateGame(new GameData(
                        game.gameID(),
                        game.whiteUsername(),
                        null,
                        game.gameName(),
                        game.game()));
            }
            connections.close(ctx.session);
            String message = auth.username() + " has left the game.";
            connections.sendNotification(ctx, command.getGameID(),
                    new NotificationMessage(message));
        } catch (DataAccessException | IOException e) {
            ctx.send(new Gson().toJson(
                    new ErrorMessage("Error: Unable to leave the game.")));
        }

    }
    private void resign(UserGameCommand command, WsMessageContext ctx) {
        try {
            AuthData auth = da.getAuth(command.getAuthToken());
            if (auth == null) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: Please log in again.")));
                return;
            }
            GameData game = da.getGame(command.getGameID());
            if (game == null) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: This game does not exist.")));
                return;
            }

            if (!auth.username().equals(game.whiteUsername()) &&
                    !auth.username().equals(game.blackUsername())) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: Observers cannot resign.")));
                return;
            }
            ChessGame.TeamColor turn = game.game().getTeamTurn();
            if (turn == null ||
                    game.game().isInCheckmate(turn) ||
                    game.game().isInStalemate(turn)) {
                ctx.send(new Gson().toJson(
                        new ErrorMessage("Error: The game is already over.")));
                return;
            }
            game.game().setTeamTurn(null);
            da.updateGame(game);
            connections.sendGame(command.getGameID(),
                    new LoadGameMessage(game.game()));
            String message = auth.username() + " has resigned.";

            connections.sendNotificationAll(command.getGameID(),
                    new NotificationMessage(message));
        } catch (DataAccessException | IOException e) {
            ctx.send(new Gson().toJson(
                    new ErrorMessage("Error: Unable to resign.")));

        }

    }

    private String toChessNotation(int row, int col) {
        char file = (char) ('a' + col - 1);
        return "" + file + row;
    }
}
