package websocket;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;


public class ConnectionManager {
    private final Map<Integer, Set<Connection>> chessGameConnectionMap = new ConcurrentHashMap<>();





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
}
