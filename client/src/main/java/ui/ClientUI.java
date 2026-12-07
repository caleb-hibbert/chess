package ui;
import chess.*;
import client.ServerFacade;
import client.State;
import client.WebSocketFacade;
import exception.ResponseException;
import model.AuthData;
import model.GameData;
import service.GameService;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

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


    public ClientUI(ServerFacade facade) {
        this.facade = facade;
    }

    public void run(){
        System.out.println("\nWelcome to 240 chess. Type Help to get started.\n");
        System.out.println(help());
        Scanner scanner = new Scanner(System.in);

        var result = "";

        while (!result.equals("quit")){
            printPrompt();
            String input = scanner.nextLine().trim();

            try{
                result = eval(input);

                System.out.print(result);
            }
            catch (Throwable e){
                var msg = e.toString();
                System.out.print(msg);
            }
        }
        System.out.println();
    }


    public String eval(String input){
        try{
            if (waitingForResignationConfirmation){
                waitingForResignationConfirmation = false;
                if (input.toLowerCase().equals("yes")){
                    webSocketFacade.resign(authData.authToken(), currentGameID);
                    System.out.println("Resignation Submitted");
                }
                else if (input.toLowerCase().equals("no")){
                    System.out.println("Resignation cancelled");
                }
                else{
                    System.out.println("Enter Yes or No to confirm or cancel your resignation from this game");
                }
            }
        }
        catch (ResponseException e){
            return e.getMessage();
        }

        try{
            String[] tokens = input.toLowerCase().split(" ");
            String operation;
            if (tokens.length > 0){
                operation = tokens[0];
            }
            else{
                operation = "help";
            }
            String[] params = Arrays.copyOfRange(tokens, 1, tokens.length);

            return switch (operation){
                case "register" -> {
                    if (params.length != 3){
                        yield "Incorrect number of arguments entered for Register - use the format \"Register <USERNAME> <PASSWORD> <EMAIL>\"";
                    }
                    yield register(params[0], params[1], params[2]);
                }
                case "login" -> {
                    if (params.length != 2){
                        yield "Incorrect number of arguments entered for Login - use the format \"Login <USERNAME> <PASSWORD>\"";
                    }
                    yield login(params[0], params[1]);
                }
                case "logout" -> {
                    if (params.length != 0){
                        yield "Incorrect number of arguments entered for Logout - use the format \"Logout\"";
                    }
                    yield logout();
                }
                case "create" -> {
                    if (params.length != 1){
                        yield "Incorrect number of arguments entered for Create - use the format \"Create <GAME_NAME>\"";
                    }
                    yield createGame(params[0]);
                }
                case "list" -> {
                    if (params.length != 0){
                        yield "Incorrect number of arguments entered for List - use the format \"List\"";
                    }
                    yield listGames();
                }
                case "join" -> {
                    if (params.length != 2 ){
                        yield "Incorrect number of arguments entered for Join - use the format \"Join <WHITE|BLACK> <GAME_NUMBER>\"";
                    }
                    try{
                        Integer.valueOf(params[1]);
                    }
                    catch (NumberFormatException exception){
                        yield "Incorrect formatting of arguments entered for Join - use the format \"Observe <GAME_NUMBER>\"";
                    }
                    yield joinGame(params[0].toUpperCase(), Integer.parseInt(params[1]));
                }
                case "observe" -> {
                    if (params.length != 1){
                        yield "Incorrect number of arguments entered for Observe - use the format \"Observe <GAME_NUMBER>\"";
                    }
                    try{
                        Integer.valueOf(params[0]);
                    }
                    catch (NumberFormatException exception){
                        yield "Incorrect formatting of arguments entered for Observe - use the format \"Observe <GAME_NUMBER>\"";
                    }
                    yield observeGame(Integer.parseInt(params[0]));
                }
                case "testmove" -> {
                    if (webSocketFacade == null || currentGameID == -1) {
                        yield "You must join or observe a game first.";
                    }

                    ChessMove move = new ChessMove(new ChessPosition(2, 5), new ChessPosition(4, 5), null );
                    webSocketFacade.makeMove(authData.authToken(), currentGameID, move);
                    yield "Move submitted";
                }
                case "move" -> {
                    if (params.length != 2 && params.length != 3){
                        yield "Incorrect number of arguments entered for Move - use the format \"Move <START_POSITION END_POSITION> [PROMOTION], with a space between. Example: \"move a2 a3\" for a normal move, or \"move a7 a8 q\" if promoting a pawn to a queen. \"";
                    }
                    if (webSocketFacade == null || currentGameID == -1) {
                        yield "You must join or observe a game first.";
                    }
                    try{
                        ChessPosition startPosition = validatePositionFormat(params[0]);
                        ChessPosition endPosition = validatePositionFormat(params[1]);
                        ChessPiece.PieceType promotion = null;
                        if (params.length == 3){//if a promotion piece was specified
                            promotion = validatePromotionPieceFormat(params[2]);
                        }
                        webSocketFacade.makeMove(authData.authToken(), currentGameID, new ChessMove(startPosition, endPosition, promotion));

                        yield "Move submitted";
                    }
                    catch (IllegalArgumentException e){
                        yield e.getMessage();
                    }
                }
                case "leave" ->{
                    if (params.length != 0){
                        yield "Incorrect number of arguments entered for Leave - use the format \"Leave\"";
                    }
                    try{
                        webSocketFacade.leave(authData.authToken(), currentGameID);
                        yield "Successfully left the game";
                    }
                    catch (ResponseException e){
                        yield e.getMessage();
                    }
                }
                case "draw" ->{
                    if (params.length != 0){
                        yield "Incorrect number of arguments entered for Leave - use the format \"Leave\"";
                    }
                    try{
                        printBoard(currentTeamColor, currentGame.getBoard(), null);
                        yield "Board reprinted";
                    }
                    catch (Exception e){
                        yield e.getMessage();
                    }
                }
                case "highlight" ->{
                    if (params.length != 1){
                        yield "Incorrect number of arguments entered for Highlight - use the format \"Highlight <PIECE_POSITION>\"";
                    }
                    try{
                        yield highlightMoves(validatePositionFormat(params[0]));
                    }
                    catch (Exception e){
                        yield e.getMessage();
                    }
                }
                case "resign" ->{
                    if (params.length != 0){
                        yield "Incorrect number of arguments entered for Resign - use the format \"Resign\"";
                    }
                    try{
                        assertSignedIn();
                        if (currentGame == null){
                            yield ("You aren't currently in a game");//TODO - make sure observers can't call this
                        }
                        waitingForResignationConfirmation = true;
                        yield "Confirm your resigniation with Yes or No";
                    }
                    catch (Exception e){
                        yield e.getMessage();
                    }
                }
                case "yes" -> "";




                case "help" -> help();
                case "quit" -> "quit";
                case "clear" -> clear();

                default -> help();
            };
        }
        catch (ResponseException ex){
            return ex.getMessage();
        }
    }

    private String highlightMoves(ChessPosition position){
        ChessBoard board = currentGame.getBoard();
        ChessPiece piece = board.getPiece(position);

        if (piece == null){
            return "No piece found at the selected position";
        }
        if (piece.getTeamColor() != currentTeamColor){
            return "You can only highlight moves for your own pieces";
        }

        Collection<ChessMove> validMoves = currentGame.validMoves(position);
        Set<ChessPosition> squaresToHighlight = new HashSet<>();
        for (ChessMove move : validMoves){
            squaresToHighlight.add(move.getEndPosition());
        }
        printBoard(currentTeamColor, currentGame.getBoard(), squaresToHighlight);
        //TODO - print board with valid moves highlighted
        return "Valid moves highlighted for selected piece";

    }

    private ChessPiece.PieceType validatePromotionPieceFormat(String input) {
        return switch (input.toLowerCase()) {
            case "q" -> ChessPiece.PieceType.QUEEN;
            case "r" -> ChessPiece.PieceType.ROOK;
            case "b" -> ChessPiece.PieceType.BISHOP;
            case "n" -> ChessPiece.PieceType.KNIGHT;
            default -> throw new IllegalArgumentException("Invalid promotion piece. Use q, r, b, or n.");
        };
    }


    ChessPosition validatePositionFormat(String position){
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
        //reconnectToPreviousGame(); TODO - re-enable after testing done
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
        GameData selectedGame = listOfGames.get(gameListID - 1);
        try{
            connectToGame(selectedGame.gameID());
            currentTeamColor = ChessGame.TeamColor.WHITE;
        }
        catch (IndexOutOfBoundsException exception){
            return String.format(
                    "The game you tried to observe (%d) doesn't exist." +
                            " Valid game numbers currently range from 1 to %d", gameListID, listOfGames.size());
        }

        return String.format("Now observing the game %s", selectedGame.gameName());
    }


    public String help() {
        if (state == State.SIGNEDOUT) {
            return """
                    Register <USERNAME> <PASSWORD> <EMAIL> - Create an account
                    Login <USERNAME> <PASSWORD> - Play or watch chess games
                    Help - Get help with possible commands
                    Quit - Quit the chess program
                    
                    Select an option:
                    """;
        }
        return """
                Logout - Sign out of the Chess program
                List - List all chess games
                Create <GAME_NAME> - Create a new chess game
                Join <WHITE|BLACK> <GAME_LIST_NUMBER> - Join a specific chess game
                Observe <GAME_LIST_NUMBER> - Observe a specific chess game
                Move <START_POSITION END_POSITION> - Move a piece from one square to another
                Draw - Redraws the chess board
                Highlight <PIECE_POSITION> - Highlights all legal moves for the selected piece
                Leave - Removes you from the game, opening your spot for another player
                Resign - Upon confirmation, forfeits the game
                Help - Get help with possible commands
                Quit - Quit the chess program
                
                Select an option:
                """;//TODO - finish adding move through resign
    }

    public String clear() throws ResponseException {// For testing, should this be removed later?
        facade.clear();
        this.username = null;
        this.authData = null;
        this.state = State.SIGNEDOUT;
        return "Databases cleared";
    }


    void printBoard(ChessGame.TeamColor teamColor, ChessBoard board, Set<ChessPosition> squaresToHighlight){
        System.out.println("\n");
        System.out.print(SET_TEXT_COLOR_BLACK);

        printTopOrBottomRow(teamColor);
        printBoardMainRows(teamColor, board, squaresToHighlight);
        printTopOrBottomRow(teamColor);
        System.out.print(RESET_TEXT_COLOR);
    }




    void printBoardMainRows(ChessGame.TeamColor teamColor, ChessBoard board, Set<ChessPosition> squaresToHighlight){
        int rowStart;
        int rowStop;
        int colStart;
        int colStop;
        int rowIncrementDirection;
        int colIncrementDirection;

        if (teamColor.equals(ChessGame.TeamColor.WHITE)){
            rowStart = 8;
            rowStop = 0;
            colStart = 1;
            colStop = 8;
            rowIncrementDirection = -1;
            colIncrementDirection = 1;
        }
        else{
            rowStart = 1;
            rowStop = 8;
            colStart = 8;
            colStop = 1;
            rowIncrementDirection = 1;
            colIncrementDirection = -1;
        }

        for (int i = rowStart; teamColor.equals(ChessGame.TeamColor.WHITE) ? i > rowStop: i<= rowStop; i+= rowIncrementDirection){
            System.out.print(SET_BG_COLOR_BLUE + " " + i + " ");

            for (int j = colStart; teamColor.equals(ChessGame.TeamColor.WHITE) ? j<=colStop: j>=colStop; j+= colIncrementDirection){

                ChessPosition position = new ChessPosition(i,j);
                String colorForSquare = (i + j) % 2 == 0 ? SET_BG_COLOR_WHITE : SET_BG_COLOR_LIGHT_GREY;

                if (squaresToHighlight != null &&  squaresToHighlight.contains(position)){
                    colorForSquare = SET_BG_COLOR_GREEN;
                }
                System.out.print(colorForSquare + findPieceToPrint(board, i, j));//row, column
            }
            System.out.print(SET_BG_COLOR_BLUE + " " + i + "  ");
            System.out.print(RESET_BG_COLOR + "\n");
        }
    }


    void printTopOrBottomRow(ChessGame.TeamColor teamColor) {
        System.out.print(SET_BG_COLOR_BLUE + EMPTY);

        if (teamColor.equals(ChessGame.TeamColor.WHITE)){
            System.out.print(" a   b   c  d   e   f  g   h ");

        }
        else{
            System.out.print(" h   g   f  e   d   c  b   a ");
        }
        System.out.print(SET_BG_COLOR_BLUE + EMPTY);

        System.out.print(RESET_BG_COLOR);
        System.out.println();
    }


    String findPieceToPrint(ChessBoard board, int row, int col){
        String pieceSymbol = EMPTY;
        ChessPiece piece = board.getPiece(new ChessPosition(row,col));
        if (piece != null){
            String pieceString = piece.getTeamColor() + "_" + piece.getPieceType().toString();
            pieceSymbol = getPieceSymbol(pieceString);
        }
        return pieceSymbol;
    }



    private String getPieceSymbol(String pieceType){
        return switch (pieceType){
            case "WHITE_KING" -> WHITE_KING;
            case "WHITE_QUEEN" -> EscapeSequences.WHITE_QUEEN;
            case "WHITE_BISHOP" -> EscapeSequences.WHITE_BISHOP;
            case "WHITE_KNIGHT" -> EscapeSequences.WHITE_KNIGHT;
            case "WHITE_ROOK" -> EscapeSequences.WHITE_ROOK;
            case "WHITE_PAWN" -> EscapeSequences.WHITE_PAWN;

            case "BLACK_KING" -> EscapeSequences.BLACK_KING;
            case "BLACK_QUEEN" -> EscapeSequences.BLACK_QUEEN;
            case "BLACK_BISHOP" -> EscapeSequences.BLACK_BISHOP;
            case "BLACK_KNIGHT" -> EscapeSequences.BLACK_KNIGHT;
            case "BLACK_ROOK" -> EscapeSequences.BLACK_ROOK;
            case "BLACK_PAWN" -> EscapeSequences.BLACK_PAWN;

            default -> EMPTY;
        };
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
                ChessGame.TeamColor playerColor;

                if (authData.username().equals(gameData.whiteUsername())){
                    playerColor = ChessGame.TeamColor.WHITE;
                }
                else if (authData.username().equals(gameData.blackUsername())) {
                    playerColor = ChessGame.TeamColor.BLACK;
                }
                else{
                    playerColor = ChessGame.TeamColor.WHITE;
                }
                printBoard(playerColor, chessGame.getBoard(), null);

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
