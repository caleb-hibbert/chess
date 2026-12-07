package ui;

import chess.ChessBoard;
import chess.ChessGame;
import chess.ChessPiece;
import chess.ChessPosition;

import java.util.Set;

import static ui.EscapeSequences.*;
import static ui.EscapeSequences.RESET_BG_COLOR;
import static ui.EscapeSequences.SET_BG_COLOR_BLUE;
import static ui.EscapeSequences.SET_BG_COLOR_GREEN;
import static ui.EscapeSequences.SET_BG_COLOR_LIGHT_GREY;
import static ui.EscapeSequences.SET_BG_COLOR_WHITE;

public class BoardPrinter {

    void printBoard(ChessGame.TeamColor teamColor, ChessBoard board, Set<ChessPosition> squaresToHighlight){
        System.out.println("\n");
        System.out.print(SET_TEXT_COLOR_BLACK);

        printTopOrBottomRow(teamColor);
        printBoardMainRows(teamColor, board, squaresToHighlight);
        printTopOrBottomRow(teamColor);
        //System.out.print(RESET_TEXT_COLOR);
        System.out.print(SET_TEXT_COLOR_GREEN);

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





}
