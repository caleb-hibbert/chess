package websocket;

import io.javalin.websocket.WsContext;
import io.javalin.websocket.WsMessageContext;
import org.eclipse.jetty.websocket.api.Session;

import java.io.IOException;

public class Connection {

    public int gameID;
    public String username;
    public PlayerRole playerRole;
    public WsContext ctx;
    private final Session session;


    public enum PlayerRole {
        WHITE,
        BLACK,
        OBSERVER
    }


    public Connection(int gameID, String username, PlayerRole playerRole, WsContext ctx, Session session){
        this.gameID = gameID;
        this.username = username;
        this.playerRole = playerRole;
        this.ctx = ctx;
        this.session = session;
    }

    public Session getSession() {
        return session;
    }


    public boolean isOpen() {
        return session.isOpen();
    }


    public void send(String message) throws IOException {
        // Blocking sends must not overlap on one session. Broadcasts can come from
        // both HTTP threads and WebSocket threads, so lock on the shared session.
        synchronized (session) {
            session.getRemote().sendString(message);
        }
    }

}
