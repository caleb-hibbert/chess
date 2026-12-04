package websocket;

import chess.ChessMove;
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
    }

    public void onMessage(WsMessageContext ctx) {
        System.out.println("Websocket response: " + ctx.message());
        //wsMessageContext.send(wsMessageContext.message());

        UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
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
            connectionManager.add(new Connection(gameID, username, playerRole, ctx, ctx.session));// added ctx.session as last field, is that right?
            LoadGameMessage message = new LoadGameMessage(gameData);
            ctx.send(gson.toJson(message));
            //then send a notification message to all other clients letting them know this one just joined the game, either as a player or observer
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
            GameData gameData = gameService.getGame(gameID);

        }
        catch (InvalidRequestException | UnauthorizedException | DataAccessException e){
            ErrorMessage message = new ErrorMessage("Error - The exception was: " + e.getMessage());
            ctx.send(gson.toJson(message));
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
        System.out.println("Websocket closed");

    }
}
