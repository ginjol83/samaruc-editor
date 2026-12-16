package com.retroeditor.service.problems;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.retroeditor.service.CompilationDiagnosticParserService;

/**
 * Lista de problemas de la última compilación, a partir de la salida del compilador. Reconoce los
 * mismos formatos que el subrayado del editor ({@link CompilationDiagnosticParserService}) y
 * añade el mensaje y la columna.
 */
public final class ProblemsService {

    private static final Pattern MESSAGE = Pattern.compile(
        "(?i)\\b(?:fatal\\s+)?(?:error|warning)\\b(?:\\s*\\d+)?(?:\\s*\\[[^\\]]*\\])?\\s*[:\\-]?\\s*(.*)$");

    private final CompilationDiagnosticParserService parser;
    private final Set<Problem> problems = new LinkedHashSet<>();

    public ProblemsService() {
        this(new CompilationDiagnosticParserService());
    }

    public ProblemsService(CompilationDiagnosticParserService parser) {
        this.parser = parser;
    }

    /** El problema que describe {@code outputLine}, si es un error o aviso con fichero y línea. */
    public Optional<Problem> parse(File source, String outputLine, Function<String, File> resolver) {
        if (outputLine == null || outputLine.isBlank()) return Optional.empty();
        CompilationDiagnosticParserService.DiagnosticLocation location =
            parser.parseCompilerDiagnosticLocation(source, outputLine, resolver);
        if (location == null || location.getFile() == null || location.getLine() <= 0) return Optional.empty();
        return Optional.of(new Problem(
            location.isWarning() ? Problem.Severity.WARNING : Problem.Severity.ERROR,
            location.getFile(),
            location.getLine(),
            column(outputLine, location.getLine()),
            message(outputLine)));
    }

    /** Añade el problema de la línea, si lo hay y no estaba ya. */
    public Optional<Problem> add(File source, String outputLine, Function<String, File> resolver) {
        Optional<Problem> problem = parse(source, outputLine, resolver);
        problem.ifPresent(problems::add);
        return problem;
    }

    /** Añade un problema ya leído (por ejemplo, en otro hilo con {@link #parse}). */
    public void add(Problem problem) {
        if (problem != null) problems.add(problem);
    }

    public void clear() {
        problems.clear();
    }

    public List<Problem> all() {
        return List.copyOf(problems);
    }

    public long count(Problem.Severity severity) {
        return problems.stream().filter(p -> p.severity() == severity).count();
    }

    /**
     * Problemas de las gravedades pedidas cuyo mensaje o fichero contienen {@code query}
     * (sin distinguir mayúsculas), con los errores primero y por fichero y línea.
     */
    public List<Problem> filter(String query, boolean errors, boolean warnings) {
        String needle = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        List<Problem> result = new ArrayList<>();
        for (Problem problem : problems) {
            boolean severityShown = problem.severity() == Problem.Severity.ERROR ? errors : warnings;
            if (!severityShown) continue;
            if (!needle.isEmpty()
                    && !problem.message().toLowerCase(Locale.ROOT).contains(needle)
                    && !problem.file().getName().toLowerCase(Locale.ROOT).contains(needle)) {
                continue;
            }
            result.add(problem);
        }
        result.sort(java.util.Comparator
            .comparing(Problem::severity)
            .thenComparing(p -> p.file().getAbsolutePath().toLowerCase(Locale.ROOT))
            .thenComparingInt(Problem::line)
            .thenComparingInt(Problem::column));
        return result;
    }

    static int column(String outputLine, int line) {
        Matcher m = Pattern.compile("[:(]" + line + "[:,](\\d+)").matcher(outputLine);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    static String message(String outputLine) {
        Matcher m = MESSAGE.matcher(outputLine);
        String text = m.find() ? m.group(1).strip() : "";
        return text.isEmpty() ? outputLine.strip() : text;
    }
}
