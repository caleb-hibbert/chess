package websocket;

import io.javalin.websocket.WsContext;
import io.javalin.websocket.WsMessageContext;

import java.io.IOException;

public class Connection {

    public int gameID;
    public String username;
    public PlayerRole playerRole;
    public WsContext ctx;


    public enum PlayerRole {
        WHITE,
        BLACK,
        OBSERVER
    }


    public Connection(int gameID, String username, PlayerRole playerRole, WsContext ctx){
        this.gameID = gameID;
        this.username = username;
        this.playerRole = playerRole;
        this.ctx = ctx;
    }





//    boolean isOpen();
//    void send(String message) throws IOException;
}
