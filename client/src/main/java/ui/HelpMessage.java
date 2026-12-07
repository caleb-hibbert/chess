package ui;

import client.State;

public class HelpMessage {

    public static String getHelpMessage(State state) {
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
                """;
    }
}
