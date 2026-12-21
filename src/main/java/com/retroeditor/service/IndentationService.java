package com.retroeditor.service;

import java.util.Locale;
import java.util.regex.Pattern;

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

    /** Etiqueta de ensamblador en la columna 0 ({@code main:}, {@code .loop:}, {@code @@:}). */
    private static final Pattern ASM_LABEL = Pattern.compile("[A-Za-z_.@$][\\w.@$]*::?|@@:");

    /**
     * Edicion que produce Enter: borrar {@code deleteBefore} caracteres antes
     * del cursor (espacios finales) y {@code deleteAfter} despues (espacios que
     * pasarian al principio de la linea nueva), insertar {@code insert} y dejar
     * el cursor en {@code caret} dentro de lo insertado.
     */
    public record NewlineEdit(int deleteBefore, int deleteAfter, String insert, int caret) {
    }

    private IndentationService() {
    }

    /** {@code true} si {@code fileName} es un fuente de ensamblador. */
    public static boolean isAssembly(String fileName) {
        if (fileName == null) return false;
        String name = fileName.toLowerCase(Locale.ROOT);
        return name.endsWith(".asm") || name.endsWith(".s") || name.endsWith(".z80")
                || name.endsWith(".inc") || name.endsWith(".a80") || name.endsWith(".a65");
    }

    /**
     * Sangria automatica al pulsar Enter, como en un IDE:
     * <ul>
     *   <li>la linea nueva hereda la sangria de la actual;</li>
     *   <li>tras una llave, un parentesis o un corchete de apertura se anade un
     *       nivel y, si el cursor esta justo antes del cierre, este baja a su
     *       propia linea;</li>
     *   <li>en ensamblador, tras una etiqueta en la columna 0 se anade un nivel.</li>
     * </ul>
     *
     * @param before   texto de la linea desde su inicio hasta el cursor
     * @param after    texto de la linea desde el cursor hasta su final
     * @param assembly si el fichero es de ensamblador
     */
    public static NewlineEdit newline(String before, String after, boolean assembly) {
        String head = before != null ? before : "";
        String tail = after != null ? after : "";
        String indent = leadingWhitespace(head);
        String trimmedBefore = head.stripTrailing();
        String trimmedAfter = tail.stripLeading();
        int deleteBefore = head.length() - trimmedBefore.length();
        int deleteAfter = tail.length() - trimmedAfter.length();

        char last = trimmedBefore.isEmpty() ? '\0' : trimmedBefore.charAt(trimmedBefore.length() - 1);
        boolean opensBlock = !assembly && (last == '{' || last == '(' || last == '[');
        boolean afterLabel = assembly && indent.isEmpty() && ASM_LABEL.matcher(trimmedBefore).matches();

        if (opensBlock && !trimmedAfter.isEmpty() && trimmedAfter.charAt(0) == closingOf(last)) {
            String inner = "\n" + indent + INDENT_UNIT;
            return new NewlineEdit(deleteBefore, deleteAfter, inner + "\n" + indent, inner.length());
        }
        String insert = "\n" + indent + (opensBlock || afterLabel ? INDENT_UNIT : "");
        return new NewlineEdit(deleteBefore, deleteAfter, insert, insert.length());
    }

    /**
     * Caracteres que hay que borrar antes del cursor al escribir una llave de cierre:
     * si la linea solo tiene espacios hasta el cursor, la llave pierde un nivel.
     */
    public static int closingBraceOutdent(String before) {
        if (before == null || before.isEmpty() || !before.isBlank()) return 0;
        return outdentLength(before);
    }

    /**
     * Caracteres que borra Retroceso dentro de la sangria: hasta la parada de
     * tabulacion anterior si antes del cursor solo hay espacios, o {@code 0}
     * para dejar el comportamiento normal (borrar un caracter).
     */
    public static int backspaceLength(String before) {
        if (before == null || before.isEmpty()) return 0;
        for (int i = 0; i < before.length(); i++) {
            if (before.charAt(i) != ' ') return 0;
        }
        int toPreviousStop = before.length() % TAB_SIZE;
        return toPreviousStop == 0 ? TAB_SIZE : toPreviousStop;
    }

    /**
     * Si el cursor esta entre una pareja vacia, como {@code (|)} o {@code "|"}:
     * entonces Retroceso borra las dos mitades, la que escribio el autocierre incluida.
     */
    public static boolean isEmptyPair(char before, char after) {
        return switch (before) {
            case '(' -> after == ')';
            case '[' -> after == ']';
            case '{' -> after == '}';
            case '"' -> after == '"';
            case '\'' -> after == '\'';
            default -> false;
        };
    }

    /**
     * Columna a la que lleva Inicio: al primer caracter no blanco de la linea
     * o, si el cursor ya esta ahi, a la columna 0.
     */
    public static int smartHomeColumn(String line, int caretColumn) {
        int firstText = line == null ? 0 : leadingWhitespace(line).length();
        return caretColumn == firstText ? 0 : firstText;
    }

    private static String leadingWhitespace(String line) {
        int i = 0;
        while (i < line.length() && (line.charAt(i) == ' ' || line.charAt(i) == '\t')) i++;
        return line.substring(0, i);
    }

    private static char closingOf(char open) {
        return switch (open) {
            case '{' -> '}';
            case '(' -> ')';
            default -> ']';
        };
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
