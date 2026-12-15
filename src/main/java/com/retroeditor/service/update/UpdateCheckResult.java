package com.retroeditor.service.update;

import java.util.Objects;

/** Resultado de preguntar si hay una versión más nueva que la instalada. */
public sealed interface UpdateCheckResult
        permits UpdateCheckResult.UpToDate, UpdateCheckResult.Available, UpdateCheckResult.Failed {

    /** La instalada es la última publicada (o más nueva, en desarrollo). */
    record UpToDate(Version current) implements UpdateCheckResult {
        public UpToDate {
            Objects.requireNonNull(current, "current");
        }
    }

    /** Hay una versión publicada mayor que la instalada. */
    record Available(Version current, ReleaseInfo release) implements UpdateCheckResult {
        public Available {
            Objects.requireNonNull(current, "current");
            Objects.requireNonNull(release, "release");
        }
    }

    /** No se pudo saber. {@code detail} es técnico (para el log), no para el usuario. */
    record Failed(Reason reason, String detail) implements UpdateCheckResult {
        public Failed {
            Objects.requireNonNull(reason, "reason");
            detail = detail == null ? "" : detail;
        }
    }

    enum Reason {
        /** La versión instalada no es {@code X.Y.Z} (p. ej. {@code dev}). */
        CURRENT_VERSION_UNKNOWN,
        /** Sin conexión, DNS, timeout... */
        NETWORK,
        /** Límite de peticiones anónimas de la API de GitHub agotado. */
        RATE_LIMITED,
        /** El repositorio no tiene releases publicadas. */
        NOT_FOUND,
        /** Otro código HTTP inesperado. */
        HTTP_ERROR,
        /** JSON ilegible, o tag que no es {@code vX.Y.Z}. */
        INVALID_RESPONSE
    }
}
