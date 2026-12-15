package com.retroeditor.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Locale;
import java.util.ResourceBundle;

class LocalizedIOExceptionTest {

    @AfterEach
    void resetBundle() {
        AppLogger.setBundle(null);
    }

    @Test
    void withoutBundleUsesTheSpanishFallback() {
        AppLogger.setBundle(null);
        LocalizedIOException ex = new LocalizedIOException("github.error.repoNotFound",
            "No se encontró el repositorio {0}/{1} (HTTP 404).", "ana", "juego");
        Assertions.assertEquals("No se encontró el repositorio ana/juego (HTTP 404).", ex.getMessage());
    }

    @Test
    void usesTheActiveBundleWhenTheMessageIsRead() {
        LocalizedIOException ex = new LocalizedIOException("github.error.repoNotFound",
            "No se encontró el repositorio {0}/{1} (HTTP 404).", "ana", "juego");
        AppLogger.setBundle(ResourceBundle.getBundle("i18n.MessagesBundle", Locale.ENGLISH));
        Assertions.assertEquals("Repository ana/juego not found (HTTP 404).", ex.getMessage());
        Assertions.assertEquals(ex.getMessage(), ex.getLocalizedMessage());
    }

    @Test
    void doubledApostrophesBecomeOne() {
        AppLogger.setBundle(ResourceBundle.getBundle("i18n.MessagesBundle", Locale.FRENCH));
        LocalizedIOException ex = new LocalizedIOException("github.error.extract",
            "No se pudo extraer el repositorio en: {0}", "C:/juegos");
        Assertions.assertEquals("Impossible d'extraire le dépôt dans : C:/juegos", ex.getMessage());
    }

    @Test
    void missingKeyFallsBackToSpanish() {
        AppLogger.setBundle(ResourceBundle.getBundle("i18n.MessagesBundle", Locale.ENGLISH));
        LocalizedIOException ex = new LocalizedIOException("no.existe", "Texto de reserva {0}", 7);
        Assertions.assertEquals("Texto de reserva 7", ex.getMessage());
    }

    @Test
    void keepsTheCauseAndIsAnIOException() {
        IOException cause = new IOException("json roto");
        LocalizedIOException ex = new LocalizedIOException(cause, "github.error.invalidResponse",
            "Respuesta no válida de GitHub: {0}", cause.getMessage());
        Assertions.assertSame(cause, ex.getCause());
        Assertions.assertEquals("Respuesta no válida de GitHub: json roto", ex.getMessage());
        Assertions.assertEquals("github.error.invalidResponse", ex.key());
    }
}
