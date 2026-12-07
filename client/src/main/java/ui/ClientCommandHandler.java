package ui;

import exception.ResponseException;
import chess.*;

import java.util.Arrays;

public class ClientCommandHandler {
    private final ClientUI client;
    private boolean waitingForResignationConfirmation = false;

    public ClientCommandHandler(ClientUI client) {
        this.client = client;
    }
    public String eval(String input) {
        try{
            if (waitingForResignationConfirmation){
                return handleResignation(input);
            }


            String[] tokens = input.toLowerCase().split(" ");
            String operation;
            if (tokens.length > 0){
                operation = tokens[0];
            }
            else{
                operation = "help";
            }
            String[] params = Arrays.copyOfRange(tokens, 1, tokens.length);

            return switch (operation) {
                case "register" -> handleRegister(params);
                case "login" -> handleLogin(params);
                case "logout" -> handleLogout(params);
                case "create" -> handleCreate(params);
                case "list" -> handleList(params);
                case "join" -> handleJoin(params);
                case "observe" -> handleObserve(params);
                case "move" -> handleMove(params);
                case "leave" -> handleLeave(params);
                case "draw" -> handleDraw(params);
                case "highlight" -> handleHighlight(params);
                case "resign" -> handleResign(params);
                case "help" -> HelpMessage.getHelpMessage(client.getState());
                case "quit" -> "quit";
                case "clear" -> client.clear();
                default -> HelpMessage.getHelpMessage(client.getState());
            };
        }
        catch (ResponseException e){
            return e.getMessage();
        }
    }

    private String handleRegister(String[] params) throws ResponseException{
        if (params.length != 3) {
            return "Incorrect number of arguments entered for Register - use the format \"Register <USERNAME> <PASSWORD> <EMAIL>\"";
        }
        return client.register(params[0], params[1], params[2]);
    }



    private String handleLogin(String[] params) throws ResponseException{
        if (params.length != 2) {
            return "Incorrect number of arguments entered for Login - use the format \"Login <USERNAME> <PASSWORD>\"";
        }

        try {
            return client.login(params[0], params[1]);
        }
        catch (ResponseException e) {
            return e.getMessage();
        }
    }


    private String handleLogout (String[] params) throws ResponseException{
        if (params.length != 0){
            return "Incorrect number of arguments entered for Logout - use the format \"Logout\"";
        }
            return client.logout();
    }


    private String handleCreate(String[] params) throws ResponseException{
        if (params.length != 1){
            return "Incorrect number of arguments entered for Create - use the format \"Create <GAME_NAME>\"";
        }
        return client.createGame(params[0]);
    }


    private String handleList(String[] params) throws ResponseException{
        if (params.length != 0){
            return "Incorrect number of arguments entered for List - use the format \"List\"";
        }
        return client.listGames();

    }






    private String handleJoin(String[] params) throws ResponseException{
        if (params.length != 2 ){
            return "Incorrect number of arguments entered for Join - use the format \"Join <WHITE|BLACK> <GAME_NUMBER>\"";
        }
        try{
            Integer.valueOf(params[1]);
        }
        catch (NumberFormatException exception){
            return "Incorrect formatting of arguments entered for Join - use the format \"Observe <GAME_NUMBER>\"";
        }
        return client.joinGame(params[0].toUpperCase(), Integer.parseInt(params[1]));
    }

    private String handleObserve(String[] params) throws ResponseException{
        if (params.length != 1){
            return "Incorrect number of arguments entered for Observe - use the format \"Observe <GAME_NUMBER>\"";
        }
        try{
            Integer.valueOf(params[0]);
        }
        catch (NumberFormatException exception){
            return "Incorrect formatting of arguments entered for Observe - use the format \"Observe <GAME_NUMBER>\"";
        }
        try{
            return client.observeGame(Integer.parseInt(params[0]));

        }
        catch (IndexOutOfBoundsException e){
            return e.getMessage();
        }
    }

    private String handleMove(String[] params) throws ResponseException{
        if (params.length != 2 && params.length != 3){
            return "Incorrect number of arguments entered for Move - use the format " +
                    "\"Move <START_POSITION END_POSITION> [PROMOTION], " +
                    "with a space between. Example: \"move a2 a3\" for a normal move, " +
                    "or \"move a7 a8 q\" if promoting a pawn to a queen. \"";
        }

        try{
            ChessPosition startPosition = client.validatePositionFormat(params[0]);
            ChessPosition endPosition = client.validatePositionFormat(params[1]);
            ChessPiece.PieceType promotion = null;
            if (params.length == 3){//if a promotion piece was specified
                promotion = client.validatePromotionPieceFormat(params[2]);
            }

            client.submitMove(new ChessMove(startPosition, endPosition, promotion));

            return "Move submitted";
        }
        catch (IllegalArgumentException e){
            return e.getMessage();
        }

    }

    private String handleLeave(String[] params) throws ResponseException{
        if (params.length != 0){
            return "Incorrect number of arguments entered for Leave - use the format \"Leave\"";
        }
        client.leaveCurrentGame();
        return "Successfully left the game";
    }

    private String handleDraw(String[] params) throws ResponseException{
        if (params.length != 0){
            return "Incorrect number of arguments entered for Leave - use the format \"Leave\"";
        }
        client.printBoard();
        return "Board reprinted";
    }

    private String handleHighlight(String[] params) throws ResponseException{
        if (params.length != 1){
            return "Incorrect number of arguments entered for Highlight - use the format \"Highlight <PIECE_POSITION>\"";
        }
        return client.highlightMoves(client.validatePositionFormat(params[0]));

    }

    private String handleResign(String[] params) throws ResponseException{
        if (params.length != 0){
            return "Incorrect number of arguments entered for Resign - use the format \"Resign\"";
        }


        if (!client.userHasActiveGame()){
            return "You must be in a game to resign";
        }

            waitingForResignationConfirmation = true;
            return "Confirm your resigniation with Yes or No";
    }



    private String handleResignation(String input) throws ResponseException {
        if (input.equalsIgnoreCase("yes")) {
            waitingForResignationConfirmation = false;

            client.resignCurrentGame();

            return "Resignation submitted.";
        }

        if (input.equalsIgnoreCase("no")) {
            waitingForResignationConfirmation = false;
            return "Resignation cancelled.";
        }

        return "Enter yes or no to confirm or cancel your resignation.";
    }


}
