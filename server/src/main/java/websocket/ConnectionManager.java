package websocket;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;


public class ConnectionManager {
    private final Map<Connection, String> chessGameConnectionMap = new ConcurrentHashMap<>();

    public void add(Connection connection, String userName) {
        chessGameConnectionMap.put(connection, userName);
    }

    public String remove(Connection connection) {
        return chessGameConnectionMap.remove(connection);
    }







}
