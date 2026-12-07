package websocket;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPosition;
import chess.InvalidMoveException;
import com.google.gson.Gson;
import dataaccess.DataAccessException;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsMessageContext;
import model.AuthData;
import model.GameData;
import model.UserData;
import service.InvalidRequestException;
import service.UnauthorizedException;
import websocket.commands.UserGameCommand;
import service.UserService;
import service.GameService;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import org.eclipse.jetty.websocket.api.Session;
import websocket.messages.NotificationMessage;


public class WebSocketHandler {

    private final ConnectionManager connectionManager;
    private final UserService userService;
    private final GameService gameService;
    Gson gson = new Gson();

    public WebSocketHandler(ConnectionManager connections, UserService userService, GameService gameService){
        this.connectionManager = connections;
        this.userService = userService;
        this.gameService = gameService;
    }






    public void onConnect(WsConnectContext wsConnectContext) {
        System.out.println("Websocket connected");
        wsConnectContext.enableAutomaticPings();
    }

    public void onMessage(WsMessageContext ctx) {
        System.out.println("Websocket response: " + ctx.message());
        //wsMessageContext.send(wsMessageContext.message());

        UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
        System.out.println("Command type: " + command.getCommandType());
        switch (command.getCommandType()){
            case CONNECT -> {
                connect(ctx);
            }
            case MAKE_MOVE -> {
                System.out.println("Received MAKE_MOVE");
                makeMove(ctx);
                break;
            }
            case LEAVE -> {
                System.out.println("Received LEAVE");
                break;
            }
            case RESIGN -> {
                System.out.println("Received RESIGN");
                break;
            }
            default -> {
                System.out.println("RECEIVED BAD COMMAND TYPE FROM WS");
            }
        }
    }


    public void connect(WsMessageContext ctx){
        UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
        String authToken = command.getAuthToken();
        int gameID = command.getGameID();
        //need to validate auth token, get the requested game, check if joining person is player
        // or observer, register websocket connection through connectionmanager,
        // send curent game state to the connecting client with loadmessage?

        try{
            userService.checkAuthData(authToken);
            AuthData userAuthData = userService.getUserData(authToken);
            String username = userAuthData.username();
            GameData gameData = gameService.getGame(gameID);
            websocket.Connection.PlayerRole playerRole = getPlayerRole(username, gameData);
            Connection connection = new Connection(gameID, username, playerRole, ctx, ctx.session);// added ctx.session as last field, is that right?
            connectionManager.add(connection);

            System.out.println("NEW CONNECTION");
            System.out.println("Username: " + username);
            System.out.println("Session: " + ctx.session);

            LoadGameMessage message = new LoadGameMessage(gameData);
            ctx.send(gson.toJson(message));
            String notificationMessage = switch (playerRole) {
                case WHITE -> username + " joined as White";
                case BLACK -> username + " joined as Black";
                case OBSERVER -> username + " joined as an observer";
            };

            connectionManager.broadcastAll(gameID, connection, new NotificationMessage(notificationMessage));
        }
        catch (InvalidRequestException | UnauthorizedException | DataAccessException e){
            ErrorMessage message = new ErrorMessage("Error - The exception was: " + e.getMessage());
            ctx.send(gson.toJson(message));
        }
    }

    public void makeMove(WsMessageContext ctx){// public UserGameCommand(CommandType commandType, String authToken, Integer gameID, ChessMove move) {
        UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
        String authToken = command.getAuthToken();
        int gameID = command.getGameID();
        ChessMove move = command.getMove();

        try{
            userService.checkAuthData(authToken);
            AuthData userAuthData = userService.getUserData(authToken);
            String username = userAuthData.username();
            Connection connection = connectionManager.getConnection(ctx.session);
            if (connection == null) {
                throw new UnauthorizedException("No active game connection found");
            }

            GameData gameData = gameService.getGame(gameID);
            ChessGame chessGame = gameData.game();


            if (connection.gameID != gameID) {
                throw new UnauthorizedException("You are not connected to this game");
            }
            if (!connection.username.equals(username)) {
                throw new UnauthorizedException("User does not match this connection");
            }

            if (connection.playerRole == Connection.PlayerRole.OBSERVER){
                throw new UnauthorizedException("Observers cannot make moves on behalf of either team");
            }

            if (connection.playerRole == Connection.PlayerRole.WHITE && !username.equals(gameData.whiteUsername())) {
                throw new UnauthorizedException("You are not the White player and cannot make moves on their behalf");
            }

            if (connection.playerRole == Connection.PlayerRole.BLACK && !username.equals(gameData.blackUsername())) {
                throw new UnauthorizedException("You are not the Black player and cannot make moves on their behalf");
            }



            if (connection.playerRole == Connection.PlayerRole.WHITE && chessGame.getTeamTurn() != ChessGame.TeamColor.WHITE) {
                throw new UnauthorizedException("It is not White's turn");
            }
            if (connection.playerRole == Connection.PlayerRole.BLACK && chessGame.getTeamTurn() != ChessGame.TeamColor.BLACK) {
                throw new UnauthorizedException("It is not Black's turn");
            }




            if (move == null) {
                throw new InvalidRequestException("Error - No move was provided");
            }

            System.out.println("A move was attempted: " + move.toString());
            chessGame.makeMove(move);
            gameService.updateGame(gameData);
            connectionManager.broadcastAll(gameID, new LoadGameMessage(gameData));
            NotificationMessage notificationMessage = new NotificationMessage (username + " moved " + convertPositionToString(move.getStartPosition()) + " to " + convertPositionToString(move.getEndPosition()));
            connectionManager.broadcastAll(gameID, connection, notificationMessage);
        }
        catch (InvalidRequestException | UnauthorizedException | DataAccessException | InvalidMoveException e) {
            ErrorMessage message = new ErrorMessage("Error - The exception was: " + e.getMessage());
            ctx.send(gson.toJson(message));
        }
    }

    private String convertPositionToString(ChessPosition position){
        char column = (char) ('a' + position.getColumn() - 1);

        return "" + column + position.getRow();


    }

    private void leave(Session session) {
        Connection connection = connectionManager.getConnection(session);

        if (connection != null) {
            connectionManager.remove(connection);
        }
    }





    private Connection.PlayerRole getPlayerRole(String username, GameData game){
        if (username.equals(game.whiteUsername())){
            return Connection.PlayerRole.WHITE;
        }
        if (username.equals(game.blackUsername())){
            return Connection.PlayerRole.BLACK;
        }
        return Connection.PlayerRole.OBSERVER;
    }







    public void onClose(WsCloseContext wsCloseContext) {
        Connection connection = connectionManager.getConnection(wsCloseContext.session);
        leave(wsCloseContext.session);
        System.out.println("Websocket closed");

    }
}
