package client;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.WebSocket;

import com.google.gson.Gson;
import exception.ResponseException;
import jakarta.websocket.*;
import websocket.messages.NotificationMessage;
//Not using org.eclipse.jetty.websocket.api.Session;, that's a different "Session" type, not interchangeable


public class WebSocketFacade extends Endpoint {
    Session session;
    NotificationObserver notificationObserver;

    public WebSocketFacade(String url, NotificationObserver notificationObserver) throws ResponseException {// second parameter accepts anything that implements NotificationObserver
        try {
            url = url.replace("http", "ws");
            URI socketURI = new URI(url + "/ws");
            this.notificationObserver = notificationObserver;

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, socketURI);

            // Set incoming message handler
            this.session.addMessageHandler(String.class, message -> {
                NotificationMessage notification = new Gson().fromJson(message, NotificationMessage.class);
                notificationObserver.notify(notification);
            });
        } catch (DeploymentException | IOException | URISyntaxException ex) {
            throw new ResponseException(500, ex.getMessage());
        }
    }

    private void handleMessage(String message){

    }





    public boolean isOpen() {
        return session.isOpen();
    }






    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }//can leave empty



}
