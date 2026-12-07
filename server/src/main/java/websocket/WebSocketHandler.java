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
                leave(ctx);
                break;
            }
            case RESIGN -> {
                System.out.println("Received RESIGN");
                resign(ctx);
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

    private void resign(WsMessageContext ctx){
        UserGameCommand command = gson.fromJson(ctx.message(), UserGameCommand.class);
        String authToken = command.getAuthToken();
        int gameID = command.getGameID();


        try{
            userService.checkAuthData(authToken);
            AuthData userAuthData = userService.getUserData(authToken);
            String username = userAuthData.username();
            GameData gameData = gameService.getGame(gameID);
            ChessGame chessGame = gameData.game();
            ChessGame.TeamColor winner;

            Connection connection = connectionManager.getConnection(ctx.session);
            if (connection == null) {
                throw new UnauthorizedException("No active game connection found");
            }

            if (connection.gameID != gameID) {
                throw new UnauthorizedException("You are not connected to this game");
            }

            if (!connection.username.equals(username)) {
                throw new UnauthorizedException("User does not match this connection");
            }

            if (connection.playerRole == Connection.PlayerRole.OBSERVER){
                throw new UnauthorizedException("Observers cannot resign. They can stop watching the game with the \"Leave\" command");
            }

            if (chessGame.isGameOver()){
                throw new UnauthorizedException("Unable to make further moves, this game has ended");
            }


            if (chessGame.getTeamTurn() == ChessGame.TeamColor.WHITE){// if white FF's, black wins, and vice versa
                winner = ChessGame.TeamColor.BLACK;
            }
            else{
                winner = ChessGame.TeamColor.WHITE;
            }

            connectionManager.broadcastAll(gameID, new NotificationMessage(username + " resigned, leaving " + winner + " as the winner!"));
            chessGame.setGameOver();
            gameService.updateGame(gameData);
            //connectionManager.broadcastAll(gameID, new LoadGameMessage(gameData));




        }
        catch (InvalidRequestException | UnauthorizedException | DataAccessException e) {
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

            if (chessGame.isGameOver()){
                throw new UnauthorizedException("Unable to make further moves, this game has ended");
            }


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

            if (chessGame.isInCheckmate(chessGame.getTeamTurn())) {
                ChessGame.TeamColor winner;
                if (chessGame.getTeamTurn() == ChessGame.TeamColor.WHITE){
                    winner = ChessGame.TeamColor.WHITE;
                }
                else{
                    winner = ChessGame.TeamColor.BLACK;
                }
                connectionManager.broadcastAll(gameID, new NotificationMessage("Checkmate! " + winner + " wins!"));
                chessGame.setGameOver();
                gameService.updateGame(gameData);
            }
            else if (chessGame.isInStalemate(chessGame.getTeamTurn())) {
                connectionManager.broadcastAll(gameID, new NotificationMessage("Stalemate! The game is a draw."));
                chessGame.setGameOver();
                gameService.updateGame(gameData);
            }
            else if (chessGame.isInCheck(ChessGame.TeamColor.WHITE)){
                connectionManager.broadcastAll(gameID, new NotificationMessage("The WHITE player is in check!"));
            }
            else if (chessGame.isInCheck(ChessGame.TeamColor.BLACK)){
                connectionManager.broadcastAll(gameID, new NotificationMessage("The BLACK player is in check!"));
            }



            connectionManager.broadcastAll(gameID, new LoadGameMessage(gameData));
            NotificationMessage notificationMessage = new NotificationMessage (username + " moved " +
                    convertPositionToString(move.getStartPosition()) + " to " +
                    convertPositionToString(move.getEndPosition()));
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


    private void leave(WsMessageContext ctx) {
        Connection connection = connectionManager.getConnection(ctx.session);

        if (connection == null) {
            return;
        }

        try{
            int gameID = connection.gameID;
            String username = connection.username;
            GameData gameData = gameService.getGame(gameID);

            NotificationMessage notificationMessage = new NotificationMessage(username + "has left the game.");
            if (connection.playerRole == Connection.PlayerRole.WHITE && username.equals(gameData.whiteUsername())){
                gameService.updateGame(new GameData(gameID, null, gameData.blackUsername(), gameData.gameName(), gameData.game()));
                notificationMessage = new NotificationMessage(username + " has left the game. Their spot on the WHITE team is now open.");
            }
            else if (connection.playerRole == Connection.PlayerRole.BLACK && username.equals(gameData.blackUsername())) {
                gameService.updateGame(new GameData(gameID, gameData.whiteUsername(), null, gameData.gameName(), gameData.game()));
                notificationMessage = new NotificationMessage(username + " has left the game. Their spot on the BLACK team is now open.");

            }//update game and set the leaver's seat to null to free it up
            else if (connection.playerRole == Connection.PlayerRole.OBSERVER){
                notificationMessage = new NotificationMessage(username + " is no longer observing the game.");
            }



            connectionManager.remove(connection);
            connectionManager.broadcastAll(gameID, notificationMessage);

        }
        catch (DataAccessException e){
            System.out.println("Error leaving game: " + e.getMessage());
        }

        finally{
            try {
                connection.getSession().close();
            } catch (Exception e) {
                System.out.println("Error closing WebSocket: " + e.getMessage());
            }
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
        if (connection != null){
            connectionManager.remove(connection);
        }
        System.out.println("Websocket closed");

    }
}
