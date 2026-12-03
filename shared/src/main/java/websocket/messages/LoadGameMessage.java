package websocket.messages;

import chess.ChessGame;
import model.GameData;

public class LoadGameMessage extends ServerMessage {
    private final GameData gameData;

    public LoadGameMessage(GameData game){
        super(ServerMessageType.LOAD_GAME);
        this.gameData = game;
    }

    public GameData returnErrorMessage(){
        return gameData;
    }


}
