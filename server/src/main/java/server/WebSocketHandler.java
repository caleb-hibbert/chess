package server;

import com.google.gson.Gson;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsMessageContext;
import websocket.commands.UserGameCommand;

public class WebSocketHandler {

    //private final ConnectionManager connections;

    public WebSocketHandler(){
        //this.connections = connections;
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

            }
            case MAKE_MOVE -> {
                System.out.println("fs");
            }
            case LEAVE -> {

            }
            case RESIGN -> {

            }
        }
    }


    public void connect(){
        
    }










    public void onClose(WsCloseContext wsCloseContext) {
        System.out.println("Websocket closed");

    }
}
