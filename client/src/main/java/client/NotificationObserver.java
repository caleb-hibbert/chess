package client;


import websocket.messages.NotificationMessage;

public interface NotificationObserver {
    void notify(NotificationMessage notificationMessage);
}