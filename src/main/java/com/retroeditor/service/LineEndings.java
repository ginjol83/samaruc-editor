package com.retroeditor.service;

/**
 * Finales de linea de los ficheros de texto.
 *
 * <p>El editor (RichTextFX) trabaja siempre con {@code \n}: al cargar un
 * {@code \r\n} lo convierte sin avisar. Por eso el texto se normaliza al abrir
 * y se recuerda el final de linea original, que se vuelve a aplicar al guardar
 * para no reescribir un fichero CRLF entero como LF.</p>
 */
public enum LineEndings {

    LF("\n", "LF"),
    CRLF("\r\n", "CRLF"),
    CR("\r", "CR");

    private final String separator;
    private final String label;

    LineEndings(String separator, String label) {
        this.separator = separator;
        this.label = label;
    }

    public String separator() {
        return separator;
    }

    /** Nombre corto para la interfaz: LF, CRLF o CR. */
    public String label() {
        return label;
    }

    /**
     * Final de linea predominante en {@code text}; {@link #LF} si no tiene
     * saltos o hay empate con LF.
     */
    public static LineEndings detect(String text) {
        if (text == null || text.isEmpty()) return LF;
        int lf = 0;
        int crlf = 0;
        int cr = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r') {
                if (i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    crlf++;
                    i++;
                } else {
                    cr++;
                }
            } else if (c == '\n') {
                lf++;
            }
        }
        if (crlf > lf && crlf >= cr) return CRLF;
        if (cr > lf && cr > crlf) return CR;
        return LF;
    }

    /** {@code text} con todos sus saltos ({@code \r\n}, {@code \r}) convertidos a {@code \n}. */
    public static String normalize(String text) {
        if (text == null || text.indexOf('\r') < 0) return text;
        return text.replace("\r\n", "\n").replace('\r', '\n');
    }

    /** {@code text} con todos sus saltos convertidos a este final de linea. */
    public String apply(String text) {
        String normalized = normalize(text);
        if (this == LF || normalized == null) return normalized;
        return normalized.replace("\n", separator);
    }
}
