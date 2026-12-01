package be.thespattt.ngnl.minigame.games.chess;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Rules of the 6 x 8 "Mental Chess" board, independent of Bukkit so they can be unit tested.
 *
 * <p>Coordinates: {@code row} is the file (0 to 5, a to f) and {@code col} is the rank (0 to 7, 1 to 8).
 * White starts on ranks 1 and 2 and moves towards higher columns, black the opposite way.
 * The back rank is random with the king between the two rooks (Fischer-style), so castling follows the
 * Chess960 rule: the king ends on file b (row 1) or e (row 4) and the rook jumps to the other side of it.
 * Moves are legal only if they do not leave the own king in check; check, checkmate, stalemate, en passant
 * and castling are all handled. A pawn reaching the last rank is promoted by the caller (the game picks the
 * piece at random).</p>
 */
public final class ChessBoard {

    /** Number of files (rows of the array). */
    public static final int ROWS = 6;
    /** Number of ranks (columns of the array). */
    public static final int COLS = 8;

    /** Kind of piece. */
    public enum PieceType {
        PAWN, ROOK, KNIGHT, BISHOP, QUEEN, KING;

        /**
         * Material value of the piece, used to break ties when the game cannot end by checkmate.
         *
         * @return Value in pawns
         */
        public int value() {
            return switch (this) {
                case PAWN -> 1;
                case KNIGHT, BISHOP -> 3;
                case ROOK -> 5;
                case QUEEN -> 9;
                case KING -> 0;
            };
        }
    }

    /** A piece on the board. */
    public static final class Piece {
        private final PieceType type;
        private final boolean white;
        private boolean moved;

        /**
         * Create a piece that has not moved yet.
         *
         * @param type  Kind of piece
         * @param white True for white
         */
        public Piece(PieceType type, boolean white) {
            this.type = type;
            this.white = white;
        }

        /** @return Kind of piece */
        public PieceType getType() {
            return type;
        }

        /** @return True if white */
        public boolean isWhite() {
            return white;
        }

        /** @return True once the piece has moved (needed for castling and the pawn double step) */
        public boolean hasMoved() {
            return moved;
        }

        /**
         * One-letter symbol of the piece.
         *
         * @return P, R, N, B, Q or K
         */
        public String getSymbol() {
            return switch (type) {
                case PAWN -> "P";
                case ROOK -> "R";
                case KNIGHT -> "N";
                case BISHOP -> "B";
                case QUEEN -> "Q";
                case KING -> "K";
            };
        }

        private Piece copy() {
            Piece piece = new Piece(type, white);
            piece.moved = moved;
            return piece;
        }
    }

    /** Kind of move. */
    public enum MoveKind { NORMAL, DOUBLE_STEP, EN_PASSANT, CASTLE }

    /**
     * A legal move. For a castling move {@code toRow/toCol} is the square of the rook that takes part in it
     * (the player selects the king, then clicks his own rook), and the real destinations are in
     * {@code kingTargetRow} and {@code rookTargetRow}.
     */
    public record Move(int fromRow, int fromCol, int toRow, int toCol, MoveKind kind, int kingTargetRow, int rookTargetRow) {
        /** @return True if the move captures a piece (normally or en passant) */
        public boolean isCapture(ChessBoard board) {
            return kind == MoveKind.EN_PASSANT || (kind != MoveKind.CASTLE && board.squares[toRow][toCol] != null);
        }
    }

    private final Piece[][] squares = new Piece[ROWS][COLS];
    /** File and rank of the pawn that can be captured en passant right now (-1 if none). */
    private int enPassantRow = -1;
    private int enPassantCol = -1;

    /**
     * Empty board (for tests).
     */
    public ChessBoard() {
    }

    /**
     * Create a board with the random starting position of the mini-game.
     *
     * @param random Random source
     * @return A new board ready to play
     */
    public static ChessBoard randomStart(Random random) {
        ChessBoard board = new ChessBoard();
        for (int row = 0; row < ROWS; row++) {
            board.squares[row][1] = new Piece(PieceType.PAWN, true);
            board.squares[row][6] = new Piece(PieceType.PAWN, false);
        }
        PieceType[] layout = randomBackRank(random);
        for (int row = 0; row < ROWS; row++) {
            board.squares[row][0] = new Piece(layout[row], true);
            board.squares[ROWS - 1 - row][COLS - 1] = new Piece(layout[row], false);
        }
        return board;
    }

    /**
     * Random back rank: the king stands between the two rooks, the other three squares get two knights... see
     * the instructions of the mini-game (knights, bishops and the queen are shuffled).
     */
    private static PieceType[] randomBackRank(Random random) {
        List<Integer> positions = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
        Collections.shuffle(positions, random);
        List<Integer> sorted = new ArrayList<>(positions.subList(0, 3));
        Collections.sort(sorted);
        PieceType[] layout = new PieceType[ROWS];
        layout[sorted.get(0)] = PieceType.ROOK;
        layout[sorted.get(1)] = PieceType.KING;
        layout[sorted.get(2)] = PieceType.ROOK;
        List<PieceType> others = new ArrayList<>(List.of(PieceType.KNIGHT, PieceType.BISHOP, PieceType.BISHOP,
                PieceType.KNIGHT, PieceType.QUEEN));
        Collections.shuffle(others, random);
        int next = 0;
        for (int i = 0; i < ROWS; i++) {
            if (layout[i] == null) {
                layout[i] = others.get(next++);
            }
        }
        return layout;
    }

    /**
     * Direct access to the squares: {@code squares()[row][col]}, null when empty.
     *
     * @return The board array (not a copy)
     */
    public Piece[][] squares() {
        return squares;
    }

    /**
     * Put a piece on the board (for tests and set-ups).
     *
     * @param row   File
     * @param col   Rank
     * @param piece Piece to place (null to empty the square)
     */
    public void set(int row, int col, Piece piece) {
        squares[row][col] = piece;
    }

    // ------------------------------------------------------------------ attacks and check

    private static boolean inside(int row, int col) {
        return row >= 0 && row < ROWS && col >= 0 && col < COLS;
    }

    /**
     * Whether a square is attacked by a side.
     *
     * @param row     File of the square
     * @param col     Rank of the square
     * @param byWhite True to test the attacks of white
     * @return True if one piece of that side attacks the square
     */
    public boolean isAttacked(int row, int col, boolean byWhite) {
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                Piece piece = squares[r][c];
                if (piece != null && piece.white == byWhite && attacks(piece, r, c, row, col)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether a piece standing on (r, c) attacks the square (tr, tc). */
    private boolean attacks(Piece piece, int r, int c, int tr, int tc) {
        int dr = tr - r;
        int dc = tc - c;
        switch (piece.type) {
            case PAWN:
                return Math.abs(dr) == 1 && dc == (piece.white ? 1 : -1);
            case KNIGHT:
                return (Math.abs(dr) == 1 && Math.abs(dc) == 2) || (Math.abs(dr) == 2 && Math.abs(dc) == 1);
            case KING:
                return Math.max(Math.abs(dr), Math.abs(dc)) == 1;
            case ROOK:
                return (dr == 0 || dc == 0) && clearBetween(r, c, tr, tc);
            case BISHOP:
                return Math.abs(dr) == Math.abs(dc) && dr != 0 && clearBetween(r, c, tr, tc);
            case QUEEN:
                return ((dr == 0 || dc == 0) || Math.abs(dr) == Math.abs(dc)) && (dr != 0 || dc != 0) && clearBetween(r, c, tr, tc);
            default:
                return false;
        }
    }

    /** True if every square strictly between two aligned squares is empty. */
    private boolean clearBetween(int r, int c, int tr, int tc) {
        int stepR = Integer.signum(tr - r);
        int stepC = Integer.signum(tc - c);
        int cr = r + stepR;
        int cc = c + stepC;
        while (cr != tr || cc != tc) {
            if (squares[cr][cc] != null) {
                return false;
            }
            cr += stepR;
            cc += stepC;
        }
        return true;
    }

    /**
     * Whether the king of a side is in check.
     *
     * @param white True for the white king
     * @return True if the king is attacked (false if the side has no king)
     */
    public boolean isInCheck(boolean white) {
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                Piece piece = squares[r][c];
                if (piece != null && piece.type == PieceType.KING && piece.white == white) {
                    return isAttacked(r, c, !white);
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ move generation

    /**
     * Legal moves of the piece standing on a square.
     *
     * @param row File
     * @param col Rank
     * @return Legal moves (empty if the square is empty)
     */
    public List<Move> legalMoves(int row, int col) {
        Piece piece = squares[row][col];
        List<Move> legal = new ArrayList<>();
        if (piece == null) {
            return legal;
        }
        for (Move move : pseudoLegalMoves(row, col, piece)) {
            if (!leavesKingInCheck(move, piece.white)) {
                legal.add(move);
            }
        }
        if (piece.type == PieceType.KING) {
            legal.addAll(castlingMoves(row, col, piece));
        }
        return legal;
    }

    /**
     * Legal moves of a whole side.
     *
     * @param white True for white
     * @return All legal moves
     */
    public List<Move> allLegalMoves(boolean white) {
        List<Move> moves = new ArrayList<>();
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (squares[r][c] != null && squares[r][c].white == white) {
                    moves.addAll(legalMoves(r, c));
                }
            }
        }
        return moves;
    }

    /**
     * Whether a side can make at least one legal move.
     *
     * @param white True for white
     * @return True if a legal move exists
     */
    public boolean hasLegalMove(boolean white) {
        return !allLegalMoves(white).isEmpty();
    }

    /**
     * Find the legal move that goes from a square to another (castling: to the own rook).
     *
     * @return The move or null
     */
    public Move findMove(int fromRow, int fromCol, int toRow, int toCol) {
        for (Move move : legalMoves(fromRow, fromCol)) {
            if (move.toRow() == toRow && move.toCol() == toCol) {
                return move;
            }
        }
        return null;
    }

    private List<Move> pseudoLegalMoves(int row, int col, Piece piece) {
        List<Move> moves = new ArrayList<>();
        switch (piece.type) {
            case PAWN -> addPawnMoves(moves, row, col, piece);
            case KNIGHT -> {
                int[][] jumps = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
                for (int[] jump : jumps) {
                    addStep(moves, row, col, row + jump[0], col + jump[1], piece);
                }
            }
            case KING -> {
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        if (dr != 0 || dc != 0) {
                            addStep(moves, row, col, row + dr, col + dc, piece);
                        }
                    }
                }
            }
            case ROOK -> addSlides(moves, row, col, piece, new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}});
            case BISHOP -> addSlides(moves, row, col, piece, new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}});
            case QUEEN -> addSlides(moves, row, col, piece,
                    new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}});
        }
        return moves;
    }

    private void addStep(List<Move> moves, int row, int col, int toRow, int toCol, Piece piece) {
        if (inside(toRow, toCol) && (squares[toRow][toCol] == null || squares[toRow][toCol].white != piece.white)) {
            moves.add(new Move(row, col, toRow, toCol, MoveKind.NORMAL, -1, -1));
        }
    }

    private void addSlides(List<Move> moves, int row, int col, Piece piece, int[][] directions) {
        for (int[] dir : directions) {
            int r = row + dir[0];
            int c = col + dir[1];
            while (inside(r, c)) {
                if (squares[r][c] == null) {
                    moves.add(new Move(row, col, r, c, MoveKind.NORMAL, -1, -1));
                } else {
                    if (squares[r][c].white != piece.white) {
                        moves.add(new Move(row, col, r, c, MoveKind.NORMAL, -1, -1));
                    }
                    break;
                }
                r += dir[0];
                c += dir[1];
            }
        }
    }

    private void addPawnMoves(List<Move> moves, int row, int col, Piece piece) {
        int dir = piece.white ? 1 : -1;
        int nextCol = col + dir;
        if (inside(row, nextCol) && squares[row][nextCol] == null) {
            moves.add(new Move(row, col, row, nextCol, MoveKind.NORMAL, -1, -1));
            int startCol = piece.white ? 1 : COLS - 2;
            if (col == startCol && squares[row][col + 2 * dir] == null) {
                moves.add(new Move(row, col, row, col + 2 * dir, MoveKind.DOUBLE_STEP, -1, -1));
            }
        }
        for (int side : new int[]{-1, 1}) {
            int r = row + side;
            if (!inside(r, nextCol)) {
                continue;
            }
            if (squares[r][nextCol] != null && squares[r][nextCol].white != piece.white) {
                moves.add(new Move(row, col, r, nextCol, MoveKind.NORMAL, -1, -1));
            } else if (r == enPassantRow && col == enPassantCol && squares[r][col] != null
                    && squares[r][col].type == PieceType.PAWN && squares[r][col].white != piece.white) {
                moves.add(new Move(row, col, r, nextCol, MoveKind.EN_PASSANT, -1, -1));
            }
        }
    }

    /** Castling moves of the king standing on (row, col): one per rook that can take part. */
    private List<Move> castlingMoves(int row, int col, Piece king) {
        List<Move> moves = new ArrayList<>();
        if (king.moved || isAttacked(row, col, !king.white)) {
            return moves;
        }
        for (int rookRow = 0; rookRow < ROWS; rookRow++) {
            Piece rook = squares[rookRow][col];
            if (rook == null || rook.type != PieceType.ROOK || rook.white != king.white || rook.moved || rookRow == row) {
                continue;
            }
            int kingTarget = rookRow < row ? 1 : ROWS - 2;
            int rookTarget = rookRow < row ? 2 : ROWS - 3;
            if (canCastle(row, rookRow, kingTarget, rookTarget, col, king.white)) {
                moves.add(new Move(row, col, rookRow, col, MoveKind.CASTLE, kingTarget, rookTarget));
            }
        }
        return moves;
    }

    /**
     * Chess960 castling conditions: the squares crossed by the king and the rook are empty (apart from the two
     * castling pieces) and the king never crosses or lands on an attacked square.
     */
    private boolean canCastle(int kingRow, int rookRow, int kingTarget, int rookTarget, int col, boolean white) {
        int low = Math.min(Math.min(kingRow, kingTarget), Math.min(rookRow, rookTarget));
        int high = Math.max(Math.max(kingRow, kingTarget), Math.max(rookRow, rookTarget));
        for (int r = low; r <= high; r++) {
            if (r != kingRow && r != rookRow && squares[r][col] != null) {
                return false;
            }
        }
        Piece king = squares[kingRow][col];
        Piece rook = squares[rookRow][col];
        int step = Integer.signum(kingTarget - kingRow);
        for (int r = kingRow; ; r += step) {
            squares[kingRow][col] = null;
            squares[rookRow][col] = null;
            Piece displaced = squares[r][col];
            squares[r][col] = king;
            boolean attacked = isAttacked(r, col, !white);
            squares[r][col] = displaced;
            squares[kingRow][col] = king;
            squares[rookRow][col] = rook;
            if (attacked) {
                return false;
            }
            if (r == kingTarget || step == 0) {
                break;
            }
        }
        return true;
    }

    /** Whether a pseudo-legal move would leave the own king attacked (tested on a copy). */
    private boolean leavesKingInCheck(Move move, boolean white) {
        ChessBoard copy = copy();
        copy.applyInternal(move, null);
        return copy.isInCheck(white);
    }

    // ------------------------------------------------------------------ playing a move

    /** Result of a move, to tell the players what happened. */
    public record Outcome(boolean capture, boolean castle, boolean promoted, PieceType promotedTo) {
    }

    /**
     * Play a move. The caller must pass a move returned by {@link #legalMoves} or {@link #findMove}.
     *
     * @param move      Move to play
     * @param promotion Piece a pawn becomes when it reaches the last rank (ignored otherwise; null = queen)
     * @return What happened
     */
    public Outcome apply(Move move, PieceType promotion) {
        return applyInternal(move, promotion);
    }

    private Outcome applyInternal(Move move, PieceType promotion) {
        Piece piece = squares[move.fromRow()][move.fromCol()];
        boolean capture = move.isCapture(this);
        boolean promoted = false;
        PieceType promotedTo = null;
        int newEnPassantRow = -1;
        int newEnPassantCol = -1;

        if (move.kind() == MoveKind.CASTLE) {
            Piece rook = squares[move.toRow()][move.toCol()];
            squares[move.fromRow()][move.fromCol()] = null;
            squares[move.toRow()][move.toCol()] = null;
            squares[move.kingTargetRow()][move.fromCol()] = piece;
            squares[move.rookTargetRow()][move.fromCol()] = rook;
            piece.moved = true;
            rook.moved = true;
        } else {
            if (move.kind() == MoveKind.EN_PASSANT) {
                squares[move.toRow()][move.fromCol()] = null;
            }
            squares[move.fromRow()][move.fromCol()] = null;
            piece.moved = true;
            int lastRank = piece.white ? COLS - 1 : 0;
            if (piece.type == PieceType.PAWN && move.toCol() == lastRank) {
                promotedTo = promotion == null ? PieceType.QUEEN : promotion;
                Piece promotedPiece = new Piece(promotedTo, piece.white);
                promotedPiece.moved = true;
                squares[move.toRow()][move.toCol()] = promotedPiece;
                promoted = true;
            } else {
                squares[move.toRow()][move.toCol()] = piece;
            }
            if (move.kind() == MoveKind.DOUBLE_STEP) {
                newEnPassantRow = move.toRow();
                newEnPassantCol = move.toCol();
            }
        }
        enPassantRow = newEnPassantRow;
        enPassantCol = newEnPassantCol;
        return new Outcome(capture, move.kind() == MoveKind.CASTLE, promoted, promotedTo);
    }

    // ------------------------------------------------------------------ end of game

    /**
     * Whether a side is checkmated (in check and without any legal move).
     *
     * @param white True for white
     * @return True on checkmate
     */
    public boolean isCheckmate(boolean white) {
        return isInCheck(white) && !hasLegalMove(white);
    }

    /**
     * Whether a side is stalemated (not in check but without any legal move).
     *
     * @param white True for white
     * @return True on stalemate
     */
    public boolean isStalemate(boolean white) {
        return !isInCheck(white) && !hasLegalMove(white);
    }

    /**
     * Whether neither side can ever deliver a checkmate (only kings, or a king and a single minor piece).
     *
     * @return True on insufficient material
     */
    public boolean isInsufficientMaterial() {
        int minors = 0;
        for (Piece[] column : squares) {
            for (Piece piece : column) {
                if (piece == null || piece.type == PieceType.KING) {
                    continue;
                }
                if (piece.type == PieceType.KNIGHT || piece.type == PieceType.BISHOP) {
                    minors++;
                } else {
                    return false;
                }
            }
        }
        return minors <= 1;
    }

    /**
     * Material value of a side (used to break ties).
     *
     * @param white True for white
     * @return Sum of the piece values
     */
    public int material(boolean white) {
        int total = 0;
        for (Piece[] column : squares) {
            for (Piece piece : column) {
                if (piece != null && piece.white == white) {
                    total += piece.type.value();
                }
            }
        }
        return total;
    }

    /**
     * Deep copy of the board (pieces and en passant state).
     *
     * @return A copy
     */
    public ChessBoard copy() {
        ChessBoard copy = new ChessBoard();
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                copy.squares[r][c] = squares[r][c] == null ? null : squares[r][c].copy();
            }
        }
        copy.enPassantRow = enPassantRow;
        copy.enPassantCol = enPassantCol;
        return copy;
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder();
        for (int c = COLS - 1; c >= 0; c--) {
            for (int r = 0; r < ROWS; r++) {
                Piece piece = squares[r][c];
                text.append(piece == null ? '.' : (piece.white ? piece.getSymbol() : piece.getSymbol().toLowerCase()));
            }
            text.append('\n');
        }
        return text.toString();
    }

    /**
     * Piece types of the back rank of a side (for tests).
     *
     * @param white True for white
     * @return Types from file a to f
     */
    public PieceType[] backRank(boolean white) {
        PieceType[] types = new PieceType[ROWS];
        Arrays.setAll(types, r -> squares[r][white ? 0 : COLS - 1] == null ? null : squares[r][white ? 0 : COLS - 1].type);
        return types;
    }
}
