package websocket;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.Gson;
import websocket.messages.NotificationMessage;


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


    public void broadcastAll(int gameID, NotificationMessage notificationMessage) {
        broadcastAll(gameID, null, notificationMessage);
    }//calls below version of broadcastAll in a way to message everyone with no exclusions


    public void broadcastAll(int gameID, Connection excludeConnection, NotificationMessage notificationMessage) {
        String message = gson.toJson(notificationMessage);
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
