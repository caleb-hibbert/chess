package ui;
import chess.*;
import client.ServerFacade;
import client.State;
import client.WebSocketFacade;
import exception.ResponseException;
import model.AuthData;
import model.GameData;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;
import ui.HelpMessage.*;

import java.util.*;

import static ui.EscapeSequences.*;




public class ClientUI {
    private final ServerFacade facade;
    private State state = State.SIGNEDOUT;
    private String username = null;
    private AuthData authData;
    private int currentGameID = -1;
    ChessGame.TeamColor currentTeamColor;
    private ChessGame currentGame;
    private boolean waitingForResignationConfirmation = false;
    public static final String RESET_TEXT_COLOR_DEFAULT = "\u001B[0m";
    private WebSocketFacade webSocketFacade;
    private final BoardPrinter boardPrinter = new BoardPrinter();
    public ClientCommandHandler clientCommandHandler;


    public ClientUI(ServerFacade facade) {
        this.facade = facade;
        this.clientCommandHandler = new ClientCommandHandler(this);
    }

    public void run(){
        System.out.println("\nWelcome to 240 chess. Type Help to get started.\n");
        System.out.println(HelpMessage.getHelpMessage(state));

        Scanner scanner = new Scanner(System.in);

        var result = "";

        while (!result.equals("quit")){
            printPrompt();
            String input = scanner.nextLine().trim();

            try{
                //result = eval(input);
                result = clientCommandHandler.eval(input);

                System.out.print(result);
            }
            catch (Throwable e){
                var msg = e.toString();
                System.out.print(msg);
            }
        }
        System.out.println();
    }

    String help(){
        return HelpMessage.getHelpMessage(state);
    }


    void submitMove(ChessMove move) throws ResponseException {
        if (webSocketFacade == null || currentGameID == -1) {
            throw new ResponseException(500, "Not connected to a game");
        }

        webSocketFacade.makeMove(authData.authToken(), currentGameID, move);
    }


    void leaveCurrentGame() throws ResponseException{
        if (webSocketFacade == null){
            throw new ResponseException(500, "Not connected to a game");
        }
        webSocketFacade.leave(authData.authToken(), currentGameID);
    }

    void resignCurrentGame() throws ResponseException {
        if (webSocketFacade == null) {
            throw new ResponseException(500, "Not connected to a game");
        }

        webSocketFacade.resign(authData.authToken(), currentGameID);
    }


    void printBoard(){
        if (currentGame != null){
            boardPrinter.printBoard(currentTeamColor, currentGame.getBoard(), null);
        }
    }


    String highlightMoves(ChessPosition position) throws ResponseException{
        assertSignedIn();
        ChessBoard board = currentGame.getBoard();
        ChessPiece piece = board.getPiece(position);
        if (piece == null){
            return "The selected position was empty and valid moves cannot be highlighted for it";
        }


        Collection<ChessMove> validMoves = currentGame.validMoves(position);
        Set<ChessPosition> squaresToHighlight = new HashSet<>();
        for (ChessMove move : validMoves){
            squaresToHighlight.add(move.getEndPosition());
        }
        boardPrinter.printBoard(currentTeamColor, currentGame.getBoard(), squaresToHighlight);

        return "Valid moves highlighted for the selected position";
    }

    Boolean userHasActiveGame() {
        if (currentGame == null) {
            return false;
        }
        return true;
    }

    State getState(){
        return state;
    }


    public ChessPiece.PieceType validatePromotionPieceFormat(String input) {
        return switch (input.toLowerCase()) {
            case "q" -> ChessPiece.PieceType.QUEEN;
            case "r" -> ChessPiece.PieceType.ROOK;
            case "b" -> ChessPiece.PieceType.BISHOP;
            case "n" -> ChessPiece.PieceType.KNIGHT;
            default -> throw new IllegalArgumentException("Invalid promotion piece. Use q, r, b, or n.");
        };
    }


    public ChessPosition validatePositionFormat(String position){
        if (position == null || !position.matches("[a-h][1-8]")){
            throw new IllegalArgumentException("Invalid position inputted: " + position);
        }
        int col = position.charAt(0) - 'a' + 1;
        int row = Character.getNumericValue(position.charAt(1));
        return new ChessPosition(row, col);
    }


    public String register(String username, String password, String email) throws ResponseException {
        assertSignedOut();
        this.authData = facade.register(username, password, email);
        this.username = username;
        state = State.SIGNEDIN;
        return String.format("You've registered a new account and signed in as %s", username);
    }


    public String login(String username, String password) throws ResponseException {
        assertSignedOut();
        this.authData = facade.login(username, password);
        this.username = username;
        state = State.SIGNEDIN;
        //reconnectToPreviousGame();re-enable after testing done?
        return String.format("You're signed in as %s", username);

    }

    void reconnectToPreviousGame() throws ResponseException{//doesn't currently reconnect observers
        for (GameData game : facade.getGames(authData.authToken())){
            if (authData.username().equals(game.whiteUsername()) || authData.username().equals(game.blackUsername())){
                currentGameID = game.gameID();
                connectToGame(currentGameID);
                System.out.println("Reconnected to previous game: " + game.gameName());
                return;
            }
        }
    }


    public String logout() throws ResponseException{
        assertSignedIn();
        facade.logout(authData.authToken());
        state = State.SIGNEDOUT;
        currentGameID = -1;
        authData = null;
        String tempUsername = username;
        username = null;
        currentTeamColor = null;
        currentGame = null;
        waitingForResignationConfirmation = false;
        if (webSocketFacade != null) {
            webSocketFacade.close();
            webSocketFacade = null;
        }
        return String.format("%s has logged out", tempUsername);
    }


    public String createGame(String gameName) throws ResponseException{
        assertSignedIn();
        int gameID = facade.createGame(gameName, authData.authToken());
        return String.format("New game created called %s", gameName);
    }


    public String listGames() throws ResponseException{
        assertSignedIn();
        List<GameData> listOfGames = facade.getGames(authData.authToken());
        StringBuilder formattedListOfGames = new StringBuilder();


        for (int i = 0; i < listOfGames.size(); i++){
            formattedListOfGames.append(i+1).append(". Name: ").append(listOfGames.get(i).gameName())
                    .append(" | White Username: ").append(listOfGames.get(i).whiteUsername())
                    .append(" | Black Username: ").append(listOfGames.get(i).blackUsername()).append("\n");
        }//would a map work better here?

        return String.format("List of chess games:\n%s", formattedListOfGames);
    }


    public String joinGame(String playerColor, int gameListID) throws ResponseException{
        assertSignedIn();

        List<GameData> listOfGames = facade.getGames(authData.authToken());
        try{
            GameData selectedGame = listOfGames.get(gameListID - 1);

            facade.joinGame(authData.authToken(), playerColor, selectedGame.gameID());
            connectToGame(selectedGame.gameID());

            if (playerColor.equalsIgnoreCase("WHITE")){
                currentTeamColor = ChessGame.TeamColor.WHITE;
            }
            else if (playerColor.equalsIgnoreCase("BLACK")){
                currentTeamColor = ChessGame.TeamColor.BLACK;
            }


        }
        catch(IndexOutOfBoundsException exception){
            return String.format(
                    "The game you tried to join (%d) doesn't exist." +
                            " Valid game numbers currently range from 1 to %d", gameListID, listOfGames.size());
        }
        return String.format("Joined the game %s on the %s team", listOfGames.get((gameListID-1)).gameName(), playerColor);
    }




    public String observeGame(int gameListID) throws ResponseException{
        assertSignedIn();
        List<GameData> listOfGames = facade.getGames(authData.authToken());
        try{
            GameData selectedGame = listOfGames.get(gameListID - 1);
            connectToGame(selectedGame.gameID());
            currentTeamColor = ChessGame.TeamColor.WHITE;
            return String.format("Now observing the game %s", selectedGame.gameName());

        }
        catch (IndexOutOfBoundsException exception){
            return String.format(
                    "The game you tried to observe (%d) doesn't exist." +
                            " Valid game numbers currently range from 1 to %d", gameListID, listOfGames.size());
        }
    }

    public String clear() throws ResponseException {// For testing, should this be removed later?
        facade.clear();
        this.username = null;
        this.authData = null;
        this.state = State.SIGNEDOUT;
        return "Databases cleared";
    }


    private void printPrompt() {
        if (state == State.SIGNEDOUT){
            System.out.print("\n" + RESET_TEXT_COLOR_DEFAULT +"[LOGGED_OUT] " + ">>> " + SET_TEXT_COLOR_GREEN);
        }
        else{
            System.out.print("\n" + RESET_TEXT_COLOR_DEFAULT +"[LOGGED_IN] " + ">>> " + SET_TEXT_COLOR_GREEN);
        }
    }


    public void assertSignedIn() throws ResponseException {
        if (state == State.SIGNEDOUT) {
            throw new ResponseException(401, "You must sign in before performing that operation");
        }
    }


    public void assertSignedOut() throws ResponseException {
        if (state == State.SIGNEDIN) {
            throw new ResponseException(403, "You need to log out before performing that operation");
        }
    }


    private void handleServerMessage(ServerMessage message) {
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                LoadGameMessage loadGameMessage = (LoadGameMessage) message;
                GameData gameData = loadGameMessage.getGameData();
                ChessGame chessGame = gameData.game();
                currentGame = chessGame;
                boardPrinter.printBoard(currentTeamColor, currentGame.getBoard(), null);


            }
            case ERROR -> {
                ErrorMessage errorMessage = (ErrorMessage) message;
                System.out.println(errorMessage.returnErrorMessage());
            }
            case NOTIFICATION -> {
                NotificationMessage notificationMessage = (NotificationMessage) message;
                System.out.println("\n" + notificationMessage.returnNotificationMessage());
            }
        }
    }



    private void connectToGame(int gameID) throws ResponseException {
        if (webSocketFacade != null) {//send LEAVE first?
            webSocketFacade.close();
            webSocketFacade = null;
        }//checking for old connections and close them ^
        currentGameID = gameID;
        webSocketFacade = new WebSocketFacade(facade.getServerUrl(), this::handleServerMessage);
        webSocketFacade.connect(authData.authToken(), gameID);
    }//creates WS connection to server, sends CONNECT command




}
