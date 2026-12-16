package com.retroeditor.service.problems;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

class ProblemsServiceTest {

    private static final File DIR = new File(System.getProperty("java.io.tmpdir"), "samaruc-problems");
    private static final File MAIN = new File(DIR, "main.c");
    private final Function<String, File> resolver = raw -> {
        File file = new File(raw);
        return file.isAbsolute() ? file : new File(DIR, raw);
    };

    private final ProblemsService service = new ProblemsService();

    private Problem parse(String line) {
        return service.parse(MAIN, line, resolver).orElseThrow(() -> new AssertionError("sin problema: " + line));
    }

    @Test
    void sdccErrorWithNumber() {
        Problem problem = parse(MAIN.getAbsolutePath() + ":12: error 20: Undefined identifier 'x'");
        assertEquals(new Problem(Problem.Severity.ERROR, MAIN, 12, 0, "Undefined identifier 'x'"), problem);
        assertEquals("main.c:12", problem.location());
    }

    @Test
    void gccWarningWithColumnAndFlag() {
        Problem problem = parse("main.c:5:3: warning: unused variable 'y' [-Wunused-variable]");
        assertEquals(new Problem(Problem.Severity.WARNING, MAIN, 5, 3, "unused variable 'y' [-Wunused-variable]"), problem);
        assertEquals("main.c:5:3", problem.location());
    }

    @Test
    void cc65Error() {
        Problem problem = parse("main.c(7): Error: Call to undeclared function 'foo'");
        assertEquals(new Problem(Problem.Severity.ERROR, MAIN, 7, 0, "Call to undeclared function 'foo'"), problem);
    }

    @Test
    void linesWithoutFileAndLineAreNotProblems() {
        assertTrue(service.parse(MAIN, "Compilación finalizada. Código de salida: 1", resolver).isEmpty());
        assertTrue(service.parse(MAIN, "", resolver).isEmpty());
        assertTrue(service.parse(MAIN, "error: something went wrong", resolver).isEmpty());
    }

    @Test
    void repeatedLinesAreListedOnceAndClearEmptiesTheList() {
        service.add(MAIN, "main.c:5:3: warning: unused variable 'y'", resolver);
        service.add(MAIN, "main.c:5:3: warning: unused variable 'y'", resolver);
        service.add(MAIN, "main.c:9:1: error: expected ';'", resolver);
        assertEquals(2, service.all().size());
        assertEquals(1, service.count(Problem.Severity.ERROR));
        assertEquals(1, service.count(Problem.Severity.WARNING));
        service.clear();
        assertTrue(service.all().isEmpty());
    }

    @Test
    void filterBySeverityAndTextWithErrorsFirst() {
        service.add(MAIN, "main.c:20:1: warning: unused variable 'y'", resolver);
        service.add(MAIN, "player.c:3:1: error: expected ';'", resolver);
        service.add(MAIN, "main.c:9:1: error: unknown type 'sprite_t'", resolver);

        assertEquals(List.of(9, 3, 20), service.filter("", true, true).stream().map(Problem::line).toList());
        assertEquals(List.of(20), service.filter("", false, true).stream().map(Problem::line).toList());
        assertEquals(List.of(3), service.filter("PLAYER", true, true).stream().map(Problem::line).toList());
        assertEquals(List.of(9), service.filter("sprite", true, true).stream().map(Problem::line).toList());
    }
}
