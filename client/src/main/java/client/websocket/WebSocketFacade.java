package client.websocket;

import jakarta.websocket.*;
import com.google.gson.Gson;
import exception.ResponseException;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import websocket.messages.*;
import websocket.commands.UserGameCommand;
import websocket.commands.MakeMoveCommand;
import chess.ChessMove;

public class WebSocketFacade extends Endpoint {
    private Session session;
    private NotificationHandler notificationHandler;
    public WebSocketFacade(String url, NotificationHandler notificationHandler)
            throws ResponseException {
        try {
            url = url.replace("http", "ws");
            URI socketURI = new URI(url + "/ws");
            this.notificationHandler = notificationHandler;
            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, socketURI);
            this.session.addMessageHandler(new MessageHandler.Whole<String>() {
                @Override
                public void onMessage(String message) {
                    Gson gson = new Gson();
                    ServerMessage serverMessage = gson.fromJson(message, ServerMessage.class);

                    switch (serverMessage.getServerMessageType()) {
                        case LOAD_GAME -> notificationHandler.notify(
                                gson.fromJson(message, LoadGameMessage.class));
                        case NOTIFICATION -> notificationHandler.notify(
                                gson.fromJson(message, NotificationMessage.class));
                        case ERROR -> notificationHandler.notify(
                                gson.fromJson(message, ErrorMessage.class));
                    }
                }
            });
        } catch (DeploymentException | IOException | URISyntaxException ex) {
            throw new ResponseException(
                    ResponseException.Code.ServerError, ex.getMessage());
        }
    }
    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }
    public void connect(String authToken, int gameID) throws ResponseException {
        try {
            var command = new UserGameCommand(
                    UserGameCommand.CommandType.CONNECT, authToken, gameID);
            this.session.getBasicRemote().sendText(new Gson().toJson(command));
        } catch (IOException ex) {
            throw new ResponseException(
                    ResponseException.Code.ServerError, ex.getMessage());
        }
    }
    public void makeMove(String authToken, int gameID, ChessMove move)
            throws ResponseException {
        try {
            var command = new MakeMoveCommand(authToken, gameID, move);
            this.session.getBasicRemote().sendText(new Gson().toJson(command));
        } catch (IOException ex) {
            throw new ResponseException(
                    ResponseException.Code.ServerError, ex.getMessage());
        }
    }
    public void leave(String authToken, int gameID) throws ResponseException {
        try {
            var command = new UserGameCommand(
                    UserGameCommand.CommandType.LEAVE, authToken, gameID);
            this.session.getBasicRemote().sendText(new Gson().toJson(command));
        } catch (IOException ex) {
            throw new ResponseException(
                    ResponseException.Code.ServerError, ex.getMessage());
        }
    }
    public void resign(String authToken, int gameID) throws ResponseException {
        try {
            var command = new UserGameCommand(
                    UserGameCommand.CommandType.RESIGN, authToken, gameID);
            this.session.getBasicRemote().sendText(new Gson().toJson(command));
        } catch (IOException ex) {
            throw new ResponseException(
                    ResponseException.Code.ServerError, ex.getMessage());
        }
    }

    public void close() throws ResponseException{
        try{
            this.session.close();
        } catch(IOException e) {
            throw new ResponseException(
                    ResponseException.Code.ServerError, e.getMessage());
        }

    }

}