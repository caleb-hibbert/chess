package client;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

import chess.ChessMove;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import exception.ResponseException;
import jakarta.websocket.*;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;
//Not using org.eclipse.jetty.websocket.api.Session;, that's a different "Session" type, not interchangeable


public class WebSocketFacade extends Endpoint {
    private Session session;
    ServerMessageObserver serverMessageObserver;

    public WebSocketFacade(String url, ServerMessageObserver serverMessageObserver) throws ResponseException {// second parameter accepts anything that implements NotificationObserver
        try {
            url = url.replace("http", "ws");
            URI socketURI = new URI(url + "/ws");
            this.serverMessageObserver = serverMessageObserver;

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, socketURI);

            // Set incoming message handler
            this.session.addMessageHandler(String.class, this::handleMessage);
        } catch (DeploymentException | IOException | URISyntaxException ex) {
            throw new ResponseException(500, ex.getMessage());
        }
    }

    private void handleMessage(String message){
        Gson gson = new Gson();
        try {
            ServerMessage serverMessage = gson.fromJson(message, ServerMessage.class);
            switch (serverMessage.getServerMessageType()) {
                case LOAD_GAME -> {
                    LoadGameMessage loadGame = gson.fromJson(message, LoadGameMessage.class);
                    //System.out.println(loadGame.getGameData()); - for testing
                    serverMessageObserver.notify(loadGame);
                    break;
                }
                case ERROR -> {
                    ErrorMessage error = gson.fromJson(message, ErrorMessage.class);
                    //System.out.println(error.returnErrorMessage());
                    serverMessageObserver.notify(error);
                    break;
                }
                case NOTIFICATION -> {
                    NotificationMessage notification = gson.fromJson(message, NotificationMessage.class);
                    System.out.println(notification.returnNotificationMessage());
                    serverMessageObserver.notify(notification);
                    break;
                }
            }
        }
        catch (JsonParseException | IllegalArgumentException ex) {
            System.err.println("Invalid server message: " + ex.getMessage());
            //TODO - throw new ResponseException(500, ex.getMessage()); or this? ^
        }
    }


    public void connect(String authToken, int gameID) throws ResponseException{
        UserGameCommand command = new UserGameCommand(UserGameCommand.CommandType.CONNECT, authToken, gameID);
        sendCommand(command);
    }

    public void makeMove(String authToken, int gameID, ChessMove move) throws ResponseException{
        UserGameCommand command = new UserGameCommand(UserGameCommand.CommandType.MAKE_MOVE, authToken, gameID, move);
        sendCommand(command);
    }


    public void resign(String authToken, int gameID) throws ResponseException{
        UserGameCommand command = new UserGameCommand(UserGameCommand.CommandType.RESIGN, authToken, gameID);
        sendCommand(command);
    }

    public void leave(String authToken, int gameID) throws ResponseException{
        UserGameCommand command = new UserGameCommand(UserGameCommand.CommandType.LEAVE, authToken, gameID);
        sendCommand(command);
    }






    private void sendCommand(UserGameCommand command) throws ResponseException {
        Gson gson = new Gson();

        if (session == null || !session.isOpen()) {
            throw new ResponseException(500, "Error - WebSocket is not connected");
        }

        try {
            session.getBasicRemote().sendText(gson.toJson(command));
        } catch (IOException ex) {
            throw new ResponseException(500, ex.getMessage());
        }
    }


    public void close() throws ResponseException {
        try {
            if (isOpen()) {
                session.close();
            }
        } catch (IOException ex) {
            throw new ResponseException(500, ex.getMessage());
        }
    }
// - is this needed?


    public boolean isOpen() {
        return session.isOpen();
    }



    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }//can leave empty



}
