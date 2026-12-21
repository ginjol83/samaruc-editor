package com.retroeditor.service;

/**
 * Sangria del editor: la tecla Tab inserta espacios (nunca {@code \t}) hasta la
 * siguiente columna multiplo de {@link #TAB_SIZE}, y sangrar/desangrar lineas
 * mueve el texto de {@link #TAB_SIZE} en {@link #TAB_SIZE} columnas.
 *
 * <p>Logica pura sobre cadenas, sin JavaFX, para poder probarla sin interfaz.</p>
 */
public final class IndentationService {

    /** Columnas por nivel de sangria (y ancho con que se dibuja un {@code \t}). */
    public static final int TAB_SIZE = 4;

    /** Unidad de sangria insertada al sangrar lineas. */
    public static final String INDENT_UNIT = " ".repeat(TAB_SIZE);

    private IndentationService() {
    }

    /**
     * Columna visual tras {@code lineBeforeCaret}, contando cada {@code \t}
     * hasta la siguiente parada de tabulacion.
     */
    public static int visualColumn(String lineBeforeCaret) {
        int column = 0;
        if (lineBeforeCaret == null) return column;
        for (int i = 0; i < lineBeforeCaret.length(); i++) {
            column = lineBeforeCaret.charAt(i) == '\t'
                    ? column + TAB_SIZE - column % TAB_SIZE
                    : column + 1;
        }
        return column;
    }

    /** Espacios que inserta Tab con el cursor tras {@code lineBeforeCaret}: de 1 a {@link #TAB_SIZE}. */
    public static String spacesForTab(String lineBeforeCaret) {
        return " ".repeat(TAB_SIZE - visualColumn(lineBeforeCaret) % TAB_SIZE);
    }

    /**
     * Caracteres del principio de {@code line} que quita un desangrado: un
     * {@code \t} inicial, o hasta {@link #TAB_SIZE} espacios iniciales.
     */
    public static int outdentLength(String line) {
        if (line == null || line.isEmpty()) return 0;
        if (line.charAt(0) == '\t') return 1;
        int spaces = 0;
        while (spaces < TAB_SIZE && spaces < line.length() && line.charAt(spaces) == ' ') {
            spaces++;
        }
        return spaces;
    }

    /** Antepone {@link #INDENT_UNIT} a cada linea no vacia de {@code block}. */
    public static String indentLines(String block) {
        String[] lines = block.split("\n", -1);
        StringBuilder sb = new StringBuilder(block.length() + lines.length * TAB_SIZE);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append('\n');
            if (!lines[i].isEmpty()) sb.append(INDENT_UNIT);
            sb.append(lines[i]);
        }
        return sb.toString();
    }

    /** Quita un nivel de sangria ({@link #outdentLength}) a cada linea de {@code block}. */
    public static String outdentLines(String block) {
        String[] lines = block.split("\n", -1);
        StringBuilder sb = new StringBuilder(block.length());
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append('\n');
            sb.append(lines[i].substring(outdentLength(lines[i])));
        }
        return sb.toString();
    }
}
