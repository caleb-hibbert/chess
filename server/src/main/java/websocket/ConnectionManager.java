package websocket;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.Gson;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;
import org.eclipse.jetty.websocket.api.Session;


public class ConnectionManager {
    private final Map<Integer, Set<Connection>> chessGameConnectionMap = new ConcurrentHashMap<>();
    private static final Gson gson = new Gson();




    public void add(Connection connection) {
        chessGameConnectionMap.computeIfAbsent(connection.gameID, id -> ConcurrentHashMap.newKeySet()).add(connection);
    }

    public void remove(Connection connection) {
        Set<Connection> connections = chessGameConnectionMap.get(connection.gameID);
        if (connections != null){
            connections.remove(connection);
            if (connections.isEmpty()){
                chessGameConnectionMap.remove(connection.gameID, connections);
            }
        }
    }


    public Connection getConnection(Session session){
        for (Set<Connection> connectionSet : chessGameConnectionMap.values()) {
            for (Connection connection : connectionSet) {
                if (connection.getSession().equals(session)) {
                    return connection;
                }
            }
        }
        return null;
    }




    public void broadcastAll(int gameID, ServerMessage serverMessage) {
        broadcastAll(gameID, null, serverMessage);
    }//calls below version of broadcastAll in a way to message everyone with no exclusions


    public void broadcastAll(int gameID, Connection excludeConnection, ServerMessage serverMessage) {
        String message = gson.toJson(serverMessage);
        Set<Connection> connections = chessGameConnectionMap.get(gameID);

        if (connections == null){
            return;
        }

        for (Connection connection : connections) {
            if (connection.equals(excludeConnection)) {
                continue;
            }
            if (!connection.isOpen()) {
                remove(connection);
                continue;
            }
            try {
                connection.send(message);
            } catch (IOException ex) {
                remove(connection);
            }
        }
    }
}
