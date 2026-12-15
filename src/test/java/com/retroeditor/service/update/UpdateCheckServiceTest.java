package com.retroeditor.service.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.retroeditor.service.update.UpdateCheckResult.Available;
import com.retroeditor.service.update.UpdateCheckResult.Failed;
import com.retroeditor.service.update.UpdateCheckResult.Reason;
import com.retroeditor.service.update.UpdateCheckResult.UpToDate;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;

class UpdateCheckServiceTest {

    private static final String MSI_SHA = "2552557e17190d4b64fe6c3b85570114df82318c5b0f1f826f25b02fed773a7a";

    private HttpServer server;
    private UpdateCheckService service;
    private final AtomicReference<Integer> status = new AtomicReference<>(200);
    private final AtomicReference<String> body = new AtomicReference<>("");
    private final AtomicReference<Map<String, String>> responseHeaders = new AtomicReference<>(Map.of());
    private final AtomicReference<Headers> lastRequestHeaders = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/latest", exchange -> {
            lastRequestHeaders.set(exchange.getRequestHeaders());
            responseHeaders.get().forEach((k, v) -> exchange.getResponseHeaders().add(k, v));
            byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status.get(), bytes.length == 0 ? -1 : bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/latest");
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        service = new UpdateCheckService(client, new ObjectMapper(), uri);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    /** Respuesta con la forma real de releases/latest (recortada a los campos que se usan). */
    private static String release(String tag, String extraAssetFields) {
        return """
            {
              "tag_name": "%s",
              "name": "Samaruc %s",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/ginjol83/samaruc-releases/releases/tag/%s",
              "published_at": "2026-12-10T20:15:00Z",
              "body": "- Novedad uno\\n- Novedad dos",
              "assets": [
                {
                  "name": "samaruc-%s.jar",
                  "size": 62343626,
                  "browser_download_url": "https://github.com/ginjol83/samaruc-releases/releases/download/%s/samaruc.jar",
                  "digest": "sha256:13a11ca10011d66acf75266a831761e46b779f8a26f8bcb5e0c41e37055c4aa8"
                },
                {
                  "name": "Samaruc-Setup-%s.msi",
                  "size": 319464106,
                  "browser_download_url": "https://github.com/ginjol83/samaruc-releases/releases/download/%s/Samaruc-Setup.msi"
                  %s
                }
              ]
            }
            """.formatted(tag, tag, tag, tag, tag, tag, tag, extraAssetFields);
    }

    private static String release(String tag) {
        return release(tag, ", \"digest\": \"sha256:" + MSI_SHA.toUpperCase() + "\"");
    }

    // ---- Versiones ----

    @Test
    void newerReleaseIsAvailableWithItsNotesAndVerifiedInstaller() {
        body.set(release("v1.3.8"));
        Available available = assertInstanceOf(Available.class, service.check("1.3.7"));

        assertEquals(new Version(1, 3, 7), available.current());
        ReleaseInfo release = available.release();
        assertEquals(new Version(1, 3, 8), release.version());
        assertEquals("v1.3.8", release.tag());
        assertEquals("Samaruc v1.3.8", release.name());
        assertEquals("- Novedad uno\n- Novedad dos", release.notes());
        assertEquals(Optional.of(Instant.parse("2026-12-10T20:15:00Z")), release.publishedAt());
        assertEquals(URI.create("https://github.com/ginjol83/samaruc-releases/releases/tag/v1.3.8"), release.htmlUrl());
        assertEquals(2, release.assets().size());

        ReleaseAsset msi = release.windowsInstaller().orElseThrow();
        assertEquals("Samaruc-Setup-v1.3.8.msi", msi.name());
        assertEquals(319464106L, msi.size());
        assertEquals(Optional.of(MSI_SHA), msi.sha256());
    }

    @Test
    void sameOrOlderReleaseMeansUpToDate() {
        body.set(release("v1.3.7"));
        assertEquals(new UpToDate(new Version(1, 3, 7)), service.check("1.3.7"));

        body.set(release("v1.2.9"));
        assertEquals(new UpToDate(new Version(1, 3, 7)), service.check("1.3.7"));
    }

    @Test
    void comparesNumericallyNotAlphabetically() {
        body.set(release("v1.10.0"));
        assertInstanceOf(Available.class, service.check("1.9.9"));
    }

    @Test
    void devBuildsDoNotQueryTheApi() {
        Failed failed = assertInstanceOf(Failed.class, service.check("dev"));
        assertEquals(Reason.CURRENT_VERSION_UNKNOWN, failed.reason());
        assertNull(lastRequestHeaders.get());
    }

    @Test
    void sendsAGenericUserAgentAndNoCredentials() {
        body.set(release("v1.3.7"));
        service.check("1.3.7");
        Headers headers = lastRequestHeaders.get();
        assertEquals("Samaruc/1.3.7", headers.getFirst("User-Agent"));
        assertEquals("application/vnd.github+json", headers.getFirst("Accept"));
        assertFalse(headers.containsKey("Authorization"));
    }

    // ---- Instalador y huella ----

    @Test
    void installerWithoutDigestHasNoChecksum() {
        body.set(release("v1.3.8", ""));
        Available available = assertInstanceOf(Available.class, service.check("1.3.7"));
        assertEquals(Optional.empty(), available.release().windowsInstaller().orElseThrow().sha256());
    }

    @Test
    void malformedDigestIsIgnored() {
        body.set(release("v1.3.8", ", \"digest\": \"sha256:1234\""));
        Available available = assertInstanceOf(Available.class, service.check("1.3.7"));
        assertEquals(Optional.empty(), available.release().windowsInstaller().orElseThrow().sha256());

        body.set(release("v1.3.8", ", \"digest\": \"md5:" + MSI_SHA + "\""));
        available = assertInstanceOf(Available.class, service.check("1.3.7"));
        assertEquals(Optional.empty(), available.release().windowsInstaller().orElseThrow().sha256());
    }

    @Test
    void assetsWithoutHttpsUrlAreDropped() {
        body.set(release("v1.3.8").replace(
            "https://github.com/ginjol83/samaruc-releases/releases/download/v1.3.8/Samaruc-Setup.msi",
            "http://example.com/Samaruc-Setup.msi"));
        Available available = assertInstanceOf(Available.class, service.check("1.3.7"));
        assertEquals(1, available.release().assets().size());
        assertTrue(available.release().windowsInstaller().isEmpty());
    }

    // ---- Errores ----

    @Test
    void rateLimitIsReportedAsSuch() {
        status.set(403);
        responseHeaders.set(Map.of("x-ratelimit-remaining", "0"));
        body.set("{\"message\":\"API rate limit exceeded\"}");
        assertEquals(Reason.RATE_LIMITED, assertInstanceOf(Failed.class, service.check("1.3.7")).reason());

        status.set(429);
        responseHeaders.set(Map.of());
        assertEquals(Reason.RATE_LIMITED, assertInstanceOf(Failed.class, service.check("1.3.7")).reason());
    }

    @Test
    void forbiddenWithoutRateLimitIsAnHttpError() {
        status.set(403);
        body.set("{}");
        Failed failed = assertInstanceOf(Failed.class, service.check("1.3.7"));
        assertEquals(Reason.HTTP_ERROR, failed.reason());
        assertEquals("HTTP 403", failed.detail());
    }

    @Test
    void repositoryWithoutReleasesIsNotFound() {
        status.set(404);
        body.set("{\"message\":\"Not Found\"}");
        assertEquals(Reason.NOT_FOUND, assertInstanceOf(Failed.class, service.check("1.3.7")).reason());
    }

    @Test
    void serverErrorIsAnHttpError() {
        status.set(502);
        assertEquals(Reason.HTTP_ERROR, assertInstanceOf(Failed.class, service.check("1.3.7")).reason());
    }

    @Test
    void invalidResponsesAreRejected() {
        for (String invalid : List.of(
                "not json",
                "[]",
                release("1.3.8-beta"),
                release("latest"),
                release("v1.3.8").replace("\"prerelease\": false", "\"prerelease\": true"),
                release("v1.3.8").replace("\"draft\": false", "\"draft\": true"),
                release("v1.3.8").replace("https://github.com/ginjol83/samaruc-releases/releases/tag/v1.3.8", ""))) {
            body.set(invalid);
            Failed failed = assertInstanceOf(Failed.class, service.check("1.3.7"), invalid);
            assertEquals(Reason.INVALID_RESPONSE, failed.reason(), invalid);
        }
    }

    @Test
    void missingOptionalFieldsHaveSafeDefaults() {
        body.set("""
            {"tag_name": "v2.0.0", "html_url": "https://github.com/x/y/releases/tag/v2.0.0"}
            """);
        Available available = assertInstanceOf(Available.class, service.check("1.3.7"));
        assertEquals("v2.0.0", available.release().name());
        assertEquals("", available.release().notes());
        assertEquals(Optional.empty(), available.release().publishedAt());
        assertEquals(List.of(), available.release().assets());
    }

    @Test
    void unreachableServerIsANetworkFailure() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            closedPort = socket.getLocalPort();
        }
        UpdateCheckService offline = new UpdateCheckService(
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build(),
            new ObjectMapper(),
            URI.create("http://127.0.0.1:" + closedPort + "/latest"));
        Failed failed = assertInstanceOf(Failed.class, offline.check("1.3.7"));
        assertEquals(Reason.NETWORK, failed.reason());
    }

    @Test
    void officialRepositoryIsTheDefault() {
        assertEquals(URI.create("https://api.github.com/repos/ginjol83/samaruc-releases/releases/latest"),
            UpdateCheckService.LATEST_RELEASE_URI);
        assertEquals(UpdateCheckService.LATEST_RELEASE_URI, UpdateCheckService.latestReleaseUriFor(null));
        assertEquals(UpdateCheckService.LATEST_RELEASE_URI, UpdateCheckService.latestReleaseUriFor("  "));
    }

    @Test
    void aTestRepositoryCanBeChosen() {
        assertEquals(URI.create("https://api.github.com/repos/someone/samaruc-test.releases/releases/latest"),
            UpdateCheckService.latestReleaseUriFor(" someone/samaruc-test.releases "));
    }

    @Test
    void malformedRepositoryNamesFallBackToTheOfficialOne() {
        for (String bad : List.of("solo-nombre", "a/b/c", "../evil", "a/..", "a/b?x=1", "a/b#f", "evil.com/a b",
                "https://evil.com/x")) {
            assertEquals(UpdateCheckService.LATEST_RELEASE_URI, UpdateCheckService.latestReleaseUriFor(bad), bad);
        }
    }
}
