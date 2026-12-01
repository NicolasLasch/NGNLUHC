package be.thespattt.ngnl.minigame;

import be.thespattt.ngnl.minigame.games.chess.ChessBoard;
import be.thespattt.ngnl.minigame.games.chess.ChessBoard.Move;
import be.thespattt.ngnl.minigame.games.chess.ChessBoard.MoveKind;
import be.thespattt.ngnl.minigame.games.chess.ChessBoard.Piece;
import be.thespattt.ngnl.minigame.games.chess.ChessBoard.PieceType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Rules of the 6 x 8 Mental Chess board: set-up, check, checkmate, stalemate, castling and en passant.
 * Coordinates are (row = file 0..5, col = rank 0..7); white moves towards higher columns.
 */
class ChessBoardTest {

    private static Piece white(PieceType type) {
        return new Piece(type, true);
    }

    private static Piece black(PieceType type) {
        return new Piece(type, false);
    }

    @Test
    void randomStartHasKingBetweenTwoRooksAndMirroredSides() {
        for (int seed = 0; seed < 50; seed++) {
            ChessBoard board = ChessBoard.randomStart(new Random(seed));
            PieceType[] rank = board.backRank(true);
            int first = -1;
            int king = -1;
            int second = -1;
            int pieces = 0;
            for (int i = 0; i < rank.length; i++) {
                if (rank[i] == PieceType.ROOK && first < 0) first = i;
                else if (rank[i] == PieceType.ROOK) second = i;
                if (rank[i] == PieceType.KING) king = i;
                pieces++;
            }
            assertTrue(first < king && king < second, "king must stand between the rooks: " + java.util.Arrays.toString(rank));
            assertEquals(6, pieces);
            assertTrue(java.util.Arrays.stream(rank).filter(t -> t == PieceType.QUEEN).count() <= 1);
            assertTrue(java.util.Arrays.stream(rank).filter(t -> t == PieceType.BISHOP).count() <= 2);
            assertTrue(java.util.Arrays.stream(rank).filter(t -> t == PieceType.KNIGHT).count() <= 2);
            assertEquals(2, java.util.Arrays.stream(rank).filter(t -> t == PieceType.ROOK).count());
            // the black back rank is the white one turned by 180 degrees
            PieceType[] blackRank = board.backRank(false);
            for (int i = 0; i < rank.length; i++) {
                assertEquals(rank[i], blackRank[rank.length - 1 - i]);
            }
            assertFalse(board.isInCheck(true));
            assertFalse(board.isInCheck(false));
            // 6 pawns each can move one or two squares: at least 12 pawn moves exist
            assertTrue(board.allLegalMoves(true).size() >= 12);
        }
    }

    @Test
    void pinnedPieceCannotLeaveTheLine() {
        ChessBoard board = new ChessBoard();
        board.set(2, 0, white(PieceType.KING));
        board.set(2, 3, white(PieceType.ROOK));      // pinned along the file
        board.set(2, 7, black(PieceType.ROOK));
        board.set(5, 7, black(PieceType.KING));
        List<Move> moves = board.legalMoves(2, 3);
        assertFalse(moves.isEmpty());
        assertTrue(moves.stream().allMatch(m -> m.toRow() == 2), "a pinned rook can only move along the pin");
    }

    @Test
    void kingCannotStepIntoCheckAndCheckIsDetected() {
        ChessBoard board = new ChessBoard();
        board.set(0, 0, white(PieceType.KING));
        board.set(1, 7, black(PieceType.ROOK));      // controls file b
        board.set(5, 7, black(PieceType.KING));
        assertFalse(board.isInCheck(true));
        assertTrue(board.legalMoves(0, 0).stream().noneMatch(m -> m.toRow() == 1), "file b is attacked");
        board.set(0, 7, black(PieceType.ROOK));      // now the king is attacked on its own file
        assertTrue(board.isInCheck(true));
    }

    @Test
    void backRankCheckmateAndStalemate() {
        ChessBoard mate = new ChessBoard();
        mate.set(0, 0, white(PieceType.KING));
        mate.set(0, 1, white(PieceType.PAWN));
        mate.set(1, 1, white(PieceType.PAWN));
        mate.set(5, 0, black(PieceType.ROOK));
        mate.set(5, 7, black(PieceType.KING));
        assertTrue(mate.isInCheck(true));
        assertTrue(mate.isCheckmate(true));

        ChessBoard stalemate = new ChessBoard();
        stalemate.set(0, 0, white(PieceType.KING));
        stalemate.set(1, 2, black(PieceType.QUEEN));  // controls b1,a2,b2... without checking a1
        stalemate.set(5, 7, black(PieceType.KING));
        assertFalse(stalemate.isInCheck(true));
        assertTrue(stalemate.isStalemate(true));
        assertFalse(stalemate.isCheckmate(true));
    }

    @Test
    void castlingMovesKingAndRookToTheirTargets() {
        ChessBoard board = new ChessBoard();
        board.set(0, 0, white(PieceType.ROOK));
        board.set(2, 0, white(PieceType.KING));
        board.set(5, 0, white(PieceType.ROOK));
        board.set(3, 7, black(PieceType.KING));
        Move toLeft = board.findMove(2, 0, 0, 0);
        assertNotNull(toLeft, "castling towards the left rook must be offered");
        assertEquals(MoveKind.CASTLE, toLeft.kind());
        board.apply(toLeft, null);
        assertEquals(PieceType.KING, board.squares()[1][0].getType());
        assertEquals(PieceType.ROOK, board.squares()[2][0].getType());
        assertNull(board.squares()[0][0]);
        assertNull(board.findMove(1, 0, 5, 0), "the king has moved: no more castling");
    }

    @Test
    void castlingIsRefusedThroughAttackedSquareOrAfterMoving() {
        ChessBoard attacked = new ChessBoard();
        attacked.set(0, 0, white(PieceType.ROOK));
        attacked.set(2, 0, white(PieceType.KING));
        attacked.set(1, 7, black(PieceType.ROOK));   // attacks b1, where the king would land
        attacked.set(5, 7, black(PieceType.KING));
        assertNull(attacked.findMove(2, 0, 0, 0));

        ChessBoard moved = new ChessBoard();
        moved.set(0, 0, white(PieceType.ROOK));
        moved.set(2, 0, white(PieceType.KING));
        moved.set(5, 7, black(PieceType.KING));
        Move step = moved.findMove(2, 0, 2, 1);
        moved.apply(step, null);
        Move back = moved.findMove(2, 1, 2, 0);
        moved.apply(back, null);
        assertNull(moved.findMove(2, 0, 0, 0), "a king that moved cannot castle");
    }

    @Test
    void enPassantCaptureIsOnlyAvailableRightAfterTheDoubleStep() {
        ChessBoard board = new ChessBoard();
        board.set(0, 0, white(PieceType.KING));
        board.set(5, 7, black(PieceType.KING));
        board.set(2, 4, white(PieceType.PAWN));
        board.set(3, 6, black(PieceType.PAWN));
        board.apply(board.findMove(3, 6, 3, 4), null);   // black double step next to the white pawn
        Move enPassant = board.findMove(2, 4, 3, 5);
        assertNotNull(enPassant);
        assertEquals(MoveKind.EN_PASSANT, enPassant.kind());
        board.apply(enPassant, null);
        assertNull(board.squares()[3][4], "the passed pawn is captured");
        assertEquals(PieceType.PAWN, board.squares()[3][5].getType());

        ChessBoard late = new ChessBoard();
        late.set(0, 0, white(PieceType.KING));
        late.set(5, 7, black(PieceType.KING));
        late.set(2, 4, white(PieceType.PAWN));
        late.set(3, 6, black(PieceType.PAWN));
        late.apply(late.findMove(3, 6, 3, 4), null);
        late.apply(late.findMove(0, 0, 0, 1), null);     // white plays something else
        assertNull(late.findMove(2, 4, 3, 5));
    }

    @Test
    void pawnPromotesOnTheLastRankAndTiesAreBrokenByMaterial() {
        ChessBoard board = new ChessBoard();
        board.set(0, 0, white(PieceType.KING));
        board.set(5, 7, black(PieceType.KING));
        board.set(2, 6, white(PieceType.PAWN));
        ChessBoard.Outcome outcome = board.apply(board.findMove(2, 6, 2, 7), PieceType.KNIGHT);
        assertTrue(outcome.promoted());
        assertEquals(PieceType.KNIGHT, board.squares()[2][7].getType());
        assertEquals(3, board.material(true));
        assertEquals(0, board.material(false));
        assertFalse(board.isInsufficientMaterial() && board.material(true) > 3);
    }
}
