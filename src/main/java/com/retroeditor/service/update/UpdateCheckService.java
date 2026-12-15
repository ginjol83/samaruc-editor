package com.retroeditor.service.update;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retroeditor.service.update.UpdateCheckResult.Available;
import com.retroeditor.service.update.UpdateCheckResult.Failed;
import com.retroeditor.service.update.UpdateCheckResult.Reason;
import com.retroeditor.service.update.UpdateCheckResult.UpToDate;

/**
 * Pregunta a la API pública de GitHub cuál es la última release de Samaruc y la compara
 * con la versión instalada.
 *
 * <p>La llamada es bloqueante: hay que hacerla fuera del JavaFX Application Thread. No envía
 * token ni datos del usuario; el endpoint {@code releases/latest} ya excluye borradores y
 * prereleases.
 */
public class UpdateCheckService {

    /** Repositorio público donde se publican las releases. */
    public static final String DEFAULT_REPOSITORY = "ginjol83/samaruc-releases";

    private static final Pattern REPOSITORY_NAME = Pattern.compile("[A-Za-z0-9-]{1,39}/[A-Za-z0-9._-]{1,100}");

    /** Release estable más reciente del repositorio público de distribución. */
    public static final URI LATEST_RELEASE_URI = latestReleaseUriFor(DEFAULT_REPOSITORY);

    /**
     * Propiedad de sistema para probar las actualizaciones contra otro repositorio de GitHub
     * ({@code propietario/repositorio}), p. ej. con {@code java-options=-Dsamaruc.update.repo=...}
     * en {@code app/Samaruc.cfg} de una instalación de pruebas. Un valor mal formado se ignora.
     */
    public static final String REPOSITORY_PROPERTY = "samaruc.update.repo";

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);
    private static final Pattern SHA256_DIGEST = Pattern.compile("sha256:([0-9a-fA-F]{64})");

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final URI latestReleaseUri;

    public UpdateCheckService() {
        this(HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build(),
            new ObjectMapper(),
            latestReleaseUriFor(System.getProperty(REPOSITORY_PROPERTY)));
    }

    /**
     * Endpoint {@code releases/latest} de {@code repository}; el repositorio oficial si viene
     * vacío o no tiene la forma {@code propietario/repositorio}.
     */
    static URI latestReleaseUriFor(String repository) {
        String repo = repository == null ? "" : repository.strip();
        if (!REPOSITORY_NAME.matcher(repo).matches() || repo.contains("..")) {
            repo = DEFAULT_REPOSITORY;
        }
        return URI.create("https://api.github.com/repos/" + repo + "/releases/latest");
    }

    UpdateCheckService(HttpClient httpClient, ObjectMapper objectMapper, URI latestReleaseUri) {
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
        this.latestReleaseUri = Objects.requireNonNull(latestReleaseUri, "latestReleaseUri");
    }

    /**
     * Compara {@code installedVersion} (la de {@code AppInfo.getVersion()}) con la última release.
     */
    public UpdateCheckResult check(String installedVersion) {
        Optional<Version> current = Version.parse(installedVersion);
        if (current.isEmpty()) {
            return new Failed(Reason.CURRENT_VERSION_UNKNOWN, "versión instalada: " + installedVersion);
        }

        HttpResponse<String> response;
        try {
            response = httpClient.send(request(current.get()), HttpResponse.BodyHandlers.ofString());
        } catch (IOException ex) {
            return new Failed(Reason.NETWORK, ex.getClass().getSimpleName() + ": " + ex.getMessage());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new Failed(Reason.NETWORK, "interrumpido");
        }

        int status = response.statusCode();
        if (status == 404) {
            return new Failed(Reason.NOT_FOUND, "sin releases publicadas");
        }
        if (status == 429 || (status == 403 && isRateLimited(response))) {
            return new Failed(Reason.RATE_LIMITED, "HTTP " + status);
        }
        if (status != 200) {
            return new Failed(Reason.HTTP_ERROR, "HTTP " + status);
        }

        ReleaseInfo release;
        try {
            release = parseRelease(response.body());
        } catch (InvalidReleaseException | JsonProcessingException ex) {
            return new Failed(Reason.INVALID_RESPONSE, ex.getMessage());
        }

        if (release.version().isNewerThan(current.get())) {
            return new Available(current.get(), release);
        }
        return new UpToDate(current.get());
    }

    private HttpRequest request(Version current) {
        return HttpRequest.newBuilder(latestReleaseUri)
            .timeout(REQUEST_TIMEOUT)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Samaruc/" + current)
            .GET()
            .build();
    }

    private static boolean isRateLimited(HttpResponse<?> response) {
        return response.headers().firstValue("x-ratelimit-remaining").map("0"::equals).orElse(false);
    }

    ReleaseInfo parseRelease(String json) throws JsonProcessingException, InvalidReleaseException {
        JsonNode root = objectMapper.readTree(json);
        if (root == null || !root.isObject()) {
            throw new InvalidReleaseException("la respuesta no es un objeto JSON");
        }
        if (root.path("draft").asBoolean(false) || root.path("prerelease").asBoolean(false)) {
            throw new InvalidReleaseException("la release no es estable");
        }

        String tag = root.path("tag_name").asText("");
        Version version = Version.parse(tag)
            .orElseThrow(() -> new InvalidReleaseException("tag no válido: '" + tag + "'"));

        List<ReleaseAsset> assets = new ArrayList<>();
        for (JsonNode asset : root.path("assets")) {
            String name = asset.path("name").asText("");
            String url = asset.path("browser_download_url").asText("");
            if (name.isBlank() || !url.startsWith("https://")) continue;
            URI downloadUrl;
            try {
                downloadUrl = URI.create(url);
            } catch (IllegalArgumentException ex) {
                continue;
            }
            assets.add(new ReleaseAsset(name, asset.path("size").asLong(-1), downloadUrl, sha256(asset)));
        }

        return new ReleaseInfo(
            version,
            tag,
            root.path("name").asText(""),
            root.path("body").asText(""),
            instant(root.path("published_at").asText("")),
            htmlUrl(root.path("html_url").asText("")),
            assets);
    }

    private static Optional<String> sha256(JsonNode asset) {
        var matcher = SHA256_DIGEST.matcher(asset.path("digest").asText(""));
        return matcher.matches() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    private static Optional<Instant> instant(String text) {
        if (text.isBlank()) return Optional.empty();
        try {
            return Optional.of(Instant.parse(text));
        } catch (DateTimeParseException ex) {
            return Optional.empty();
        }
    }

    private static URI htmlUrl(String text) throws InvalidReleaseException {
        if (!text.startsWith("https://")) {
            throw new InvalidReleaseException("html_url no válida: '" + text + "'");
        }
        try {
            return URI.create(text);
        } catch (IllegalArgumentException ex) {
            throw new InvalidReleaseException("html_url no válida: '" + text + "'");
        }
    }

    static final class InvalidReleaseException extends Exception {
        InvalidReleaseException(String message) {
            super(message);
        }
    }
}
