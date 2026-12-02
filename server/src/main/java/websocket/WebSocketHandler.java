package websocket;

import com.google.gson.Gson;
import dataaccess.DataAccessException;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsMessageContext;
import model.UserData;
import service.InvalidRequestException;
import service.UnauthorizedException;
import websocket.commands.UserGameCommand;
import service.UserService;
import service.GameService;
import websocket.messages.ErrorMessage;
import websocket.messages.ServerMessage;


public class WebSocketHandler {

    private final ConnectionManager connections;
    private final UserService userService;
    private final GameService gameService;
    Gson gson = new Gson();

    public WebSocketHandler(ConnectionManager connections, UserService userService, GameService gameService){
        this.connections = connections;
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
        }
        catch (InvalidRequestException | UnauthorizedException | DataAccessException e){
            ErrorMessage message = new ErrorMessage("this is an error for bad connect due to auth token check failing!");
            ctx.send(gson.toJson(message));
        }


    }










    public void onClose(WsCloseContext wsCloseContext) {
        System.out.println("Websocket closed");

    }
}
