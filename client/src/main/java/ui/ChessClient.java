package ui;

import chess.*;
import java.util.*;
import client.ServerFacade;
import exception.ResponseException;
import client.websocket.NotificationHandler;
import websocket.messages.*;

public class ChessClient implements NotificationHandler{

    private final ServerFacade server;
    private String authToken = null;
    private State state = State.SIGNEDOUT;
    private int currentGameID;
    private ChessGame.TeamColor currentColor;
    private volatile ChessGame currentGame;
    private final Scanner scanner = new Scanner(System.in);

    public ChessClient(ServerFacade server) {
        this.server = server;
    }
    public void run() {
        System.out.println("Welcome to Chess!");
        System.out.println("Type 'help' to see available commands.");
        String result = "";

        while (!result.equals("quit")) {
            System.out.print("\n>>> ");
            String input = scanner.nextLine();

            result = eval(input);
            System.out.println(result);
        }
    }

    public String eval(String input) {
        String[] tokens = input.toLowerCase().split(" ");
        String cmd = (tokens.length > 0) ? tokens[0] : "help";
        String[] params = Arrays.copyOfRange(tokens, 1, tokens.length);
        try {
            return switch (cmd) {
                case "register" -> register(params);
                case "login" -> login(params);
                case "logout" -> logout();
                case "create" -> createGame(params);
                case "list" -> listGames();
                case "join" -> joinGame(params);
                case "observe" -> observeGame(params);
                case "redraw" -> redraw();
                case "leave" -> leaveGame();
                case "highlight" -> highlightMoves(params);
                case "move" -> makeMove(params);
                case "resign" -> resign();
                case "quit" -> "quit";
                case "help" -> help();

                default -> "Unknown command. Type 'help' for available commands.";
            };
        } catch (ResponseException ex) {
            return "Error: " + ex.getMessage();
        }
    }

    private String makeMove(String[] params) throws ResponseException {
        if (state != State.INGAME) {
            return "You are not currently in a game.";
        }
        if (currentColor == null) {
            return "Observers cannot make moves.";
        }
        if (currentGame == null) {
            return "The game is still loading.";
        }
        ChessGame.TeamColor turn = currentGame.getTeamTurn();
        if (turn == null ||
                currentGame.isInCheckmate(turn) ||
                currentGame.isInStalemate(turn)) {
            return "Game is over.";
        }
        if (params.length != 2) {
            return "Please enter the start and end positions.";
        }

        try {
            ChessPosition moveFrom = parseSquare(params[0]);
            ChessPosition moveTo = parseSquare(params[1]);
            Collection<ChessMove> validMoves = currentGame.validMoves(moveFrom);
            boolean valid = false;
            if (validMoves != null) {
                for (ChessMove move : validMoves) {
                    if (move.getEndPosition().equals(moveTo)) {
                        valid = true;
                        break;
                    }
                }
            }
            if (!valid) {
                return "That move is not valid.";
            }

            ChessPiece.PieceType promotionPiece = null;

            if (checkPromotion(moveFrom, moveTo)) {
                promotionPiece = getPromotionPiece();
            }

            ChessMove move = new ChessMove(moveFrom, moveTo, promotionPiece);
            server.makeMove(authToken, currentGameID, move);
            return "";
        } catch (Exception e) {
            return e.getMessage();
        }
    }
    private String resign() throws ResponseException {
        if (state != State.INGAME) {
            return "You are not currently in a game.";
        }
        if (currentColor == null) {
            return "Observers cannot resign.";
        }

        System.out.println("Are you sure you want to resign? (y/n)");
        String input = scanner.nextLine().toLowerCase().trim();

        if (!input.equals("y")) {
            return "Resignation cancelled.";
        }

        server.resign(authToken, currentGameID);
        return "";
    }

    public String help() {
        if (state == State.SIGNEDOUT) {
            return """
                register <USERNAME> <PASSWORD> <EMAIL> - to create an account
                login <USERNAME> <PASSWORD> - to play chess
                quit - playing chess
                help - with possible commands
                """;
        } else if (state == State.SIGNEDIN) {
            return """
                create <NAME> - a game
                list - games
                join <ID> [WHITE|BLACK] - a game
                observe <ID> - a game
                logout - when you are done
                quit - playing chess
                help - with possible commands
                """;
        } else {
            return """
                redraw - redraws the chess board
                leave - leaves the game
                resign - forfeit and end the game
                move <POSITION> <POSITION> - make a chess move
                highlight <POSITION> - shows the legal moves for a piece
                help - print possible commands
                """;
        }
    }
    @Override
    public void notify(ServerMessage message) {
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                currentGame = ((LoadGameMessage) message).getGame();
                PrintChessBoard printer = new PrintChessBoard(currentColor);
                printer.print(currentGame.getBoard());
            }
            case NOTIFICATION -> {
                String notification = ((NotificationMessage) message).getMessage();
                if (currentGame != null && notification.endsWith(" has resigned.")) {
                    currentGame.setTeamTurn(null);
                }
                System.out.println(notification);
            }
            case ERROR -> {
                System.out.println(
                        ((ErrorMessage) message).getErrorMessage());
            }
        }
    }
        private String register(String[] params) throws ResponseException{
            if (state != State.SIGNEDOUT) {
                return "You are already logged in.";
            }
            if (params.length == 3) {
                String username = params[0];
                String password = params[1];
                String email = params[2];
                if(authToken != null){
                    return "Account already registered.";
                }
                try {
                    var result = server.register(username, password, email);
                    authToken = result.authToken();
                    state = State.SIGNEDIN;
                    return "Successfully registered as " + result.username();
                } catch (ResponseException e) {
                    return ("Account already exists");
                }
            } else if(params.length > 3){
                return "Please only enter username, password, and email.";
            }
                return "Please enter username, password, and email";
        }

    private String login(String[] params) throws ResponseException {
        if (state != State.SIGNEDOUT) {
            return "You are already logged in.";
        }
        if (params.length == 2) {
            try {
                String username = params[0];
                String password = params[1];
                var result = server.login(username, password);
                authToken = result.authToken();
                state = State.SIGNEDIN;
                return "Successfully logged in as " + result.username();
            } catch(ResponseException e){
                return "Account does not exist.";
            }
        } else if (params.length > 2) {
            return "Please only enter username and password.";
        }
        return "Please enter username and password.";
    }
    private String logout() throws ResponseException {
        if (state == State.SIGNEDOUT) {
            return "You are not currently logged in.";
        }
        server.logout(authToken);
        authToken = null;
        state = State.SIGNEDOUT;
        return "User is logged out.";
    }
    private String createGame(String[] params) throws ResponseException {
        if (state != State.SIGNEDIN) {
            return "You need to be logged in order to create a game.";
        }
        if (params.length == 1) {
            String gameName = params[0];
            server.creategame(authToken, gameName);
            return "New game: " + gameName;
        } else if (params.length > 1) {
            return "Please only enter one name";
        }
        return "Please enter a name.";
    }
    private String listGames() throws ResponseException {
        if (state != State.SIGNEDIN) {
            return "You need to be logged in to list games.";
        }
        var result = server.listGames(authToken);
        var games = result.games();
        if (games.isEmpty()) {
            return "No games available.";
        }
        StringBuilder output = new StringBuilder();
        int number = 1;
        for (var game : games) {
            String white = game.whiteUsername() == null ? "Available" : game.whiteUsername();
            String black = game.blackUsername() == null ? "Available" : game.blackUsername();
            output.append(number).append(". Game: ").append(game.gameName()).append(" | WHITE: ")
                    .append(white).append(" | BLACK: ").append(black).append("\n");
            number++;
        }
        return output.toString();
    }

    private String joinGame(String[] params) throws ResponseException {
        if (state != State.SIGNEDIN) {
            return "User needs to be logged in";
        }
        if (params.length < 2) {
            return "Please enter game number and desired color.";
        }
        if (params.length > 2) {
            return "Please only enter game number and desired color.";
        }
        int gameNumber;
        try {
            gameNumber = Integer.parseInt(params[0]);
        } catch (NumberFormatException ex) {
            return "Please enter game number.";
        }
        String color = params[1].toUpperCase();
        if (!color.equals("WHITE") && !color.equals("BLACK")) {
            return "Please choose WHITE or BLACK.";
        }
        var games = server.listGames(authToken).games();
        if (gameNumber < 1 || gameNumber > games.size()) {
            return "Game does not exist.";
        }
        try {
            var game = games.get(gameNumber - 1);
            server.joinGame(authToken, color, game.gameID());
            currentGameID = game.gameID();
            currentColor = ChessGame.TeamColor.valueOf(color);
            state = State.INGAME;
            server.connect(authToken, currentGameID, this);
            return "Successfully joined " + game.gameName() + " as " + color;
        } catch (ResponseException e) {
            currentGameID = 0;
            currentColor = null;
            state = State.SIGNEDIN;
            return "Unable to join game.";
        }
    }
    private String observeGame(String[] params) throws ResponseException {
        if (state != State.SIGNEDIN) {
            return "You need to be logged in to observe";
        }

        if (params.length < 1) {
            return "Please enter game number.";
        }
        if (params.length > 1) {
            return "Please only enter one game number.";
        }
        int gameNumber;
        try {
            gameNumber = Integer.parseInt(params[0]);
        } catch (NumberFormatException ex) {
            return "Please enter game number.";
        }
        var games = server.listGames(authToken).games();
        if (gameNumber < 1 || gameNumber > games.size()) {
            return "Does not exist.";
        }
        var game = games.get(gameNumber - 1);
        currentGameID = game.gameID();
        currentColor = null;
        state = State.INGAME;
        try {
            server.connect(authToken, currentGameID, this);
        } catch (ResponseException e) {
            currentGameID = 0;
            state = State.SIGNEDIN;
            return "Unable to observe game.";
        }
        return "Observing " + game.gameName();
    }

    private String redraw() {
        if (state != State.INGAME) {
            return "You are not currently in a game.";
        }
        if (currentGame == null) {
            return "The game is still loading.";
        }
        PrintChessBoard printer = new PrintChessBoard(currentColor);
        printer.print(currentGame.getBoard());
        return "";
    }
    private String leaveGame() throws ResponseException {
        if (state != State.INGAME) {
            return "You are not currently in a game.";
        }
        server.leave(authToken, currentGameID);
        currentGameID = 0;
        currentColor = null;
        currentGame = null;
        state = State.SIGNEDIN;
        return "You have left the game.";
    }

    private ChessPosition parseSquare(String square) throws Exception {
        if (square == null || square.length() != 2) {
            throw new Exception("Incorrect position. Expected positions examples: a2, h7, etc.");
        }
        char c = Character.toLowerCase(square.charAt(0));
        char r = square.charAt(1);
        if (c < 'a' || c > 'h') {
            throw new Exception("Column must be a–h");
        }
        if (r < '1' || r > '8') {
            throw new Exception("Row must be 1–8");
        }
        int col = c - 'a' + 1;
        int row = r - '0';

        return new ChessPosition(row, col);
    }
    private String highlightMoves(String[] params) {
        if (state != State.INGAME) {
            return "You are not currently in a game.";
        }
        if (currentGame == null) {
            return "The game is still loading.";
        }
        if (params.length != 1) {
            return "Please enter only one position.";
        }
        try {
            ChessPosition position = parseSquare(params[0]);
            PrintChessBoard printer = new PrintChessBoard(currentColor);
            printer.highlightBoard(currentGame, position);
            return "";
        } catch (Exception e) {
            return e.getMessage();
        }
    }

    private boolean checkPromotion(ChessPosition start, ChessPosition end) {
        ChessPiece piece = currentGame.getBoard().getPiece(start);

        if (piece == null || piece.getPieceType() != ChessPiece.PieceType.PAWN) {
            return false;
        }
        if (piece.getTeamColor() == ChessGame.TeamColor.WHITE) {
            return end.getRow() == 8;
        }
        return end.getRow() == 1;
    }
    private ChessPiece.PieceType getPromotionPiece() {
        while (true) {
            System.out.println("What piece would you like to promote to?");
            String input = scanner.nextLine().toLowerCase().trim();
            switch (input) {
                case "queen" -> {
                    return ChessPiece.PieceType.QUEEN;
                }
                case "rook" -> {
                    return ChessPiece.PieceType.ROOK;
                }
                case "bishop" -> {
                    return ChessPiece.PieceType.BISHOP;
                }
                case "knight" -> {
                    return ChessPiece.PieceType.KNIGHT;
                }
                default -> System.out.println("Please enter a valid promotion piece.");
            }
        }
    }

    }
