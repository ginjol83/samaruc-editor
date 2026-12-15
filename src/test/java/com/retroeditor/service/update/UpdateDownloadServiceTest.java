package com.retroeditor.service.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.retroeditor.service.update.UpdateDownloadService.DownloadResult;
import com.retroeditor.service.update.UpdateDownloadService.Reason;
import com.sun.net.httpserver.HttpServer;

class UpdateDownloadServiceTest {

    private static final String NAME = "Samaruc-Setup-1.3.8.msi";

    @TempDir
    Path dir;

    private HttpServer server;
    private UpdateDownloadService service;
    private final AtomicReference<byte[]> payload = new AtomicReference<>(new byte[0]);
    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicInteger requests = new AtomicInteger();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/asset", exchange -> {
            requests.incrementAndGet();
            byte[] bytes = payload.get();
            exchange.sendResponseHeaders(status.get(), bytes.length == 0 ? -1 : bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            } catch (IOException ignored) {
                // El cliente cancela a mitad: no es un error del test.
            }
        });
        server.start();
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        service = new UpdateDownloadService(client, "1.3.7");
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private URI assetUri() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/asset");
    }

    private static byte[] content(int size) {
        byte[] bytes = new byte[size];
        for (int i = 0; i < size; i++) {
            bytes[i] = (byte) (i * 31 + 7);
        }
        return bytes;
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private ReleaseAsset asset(byte[] bytes, String sha) {
        return new ReleaseAsset(NAME, bytes.length, assetUri(), Optional.ofNullable(sha));
    }

    @Test
    void downloadsAndVerifiesTheInstaller() throws Exception {
        byte[] bytes = content(3 * 1024 * 1024 + 123);
        payload.set(bytes);
        List<long[]> progress = new ArrayList<>();

        DownloadResult result = service.download(asset(bytes, sha256(bytes)), dir,
            (done, total) -> progress.add(new long[] {done, total}), () -> false);

        DownloadResult.Downloaded downloaded = assertInstanceOf(DownloadResult.Downloaded.class, result);
        assertEquals(dir.resolve(NAME), downloaded.file());
        assertEquals(sha256(bytes), sha256(Files.readAllBytes(downloaded.file())));
        assertFalse(Files.exists(dir.resolve(NAME + ".part")));
        long[] last = progress.get(progress.size() - 1);
        assertEquals(bytes.length, last[0]);
        assertEquals(bytes.length, last[1]);
        assertTrue(progress.size() >= 3, "informa del progreso por el camino");
    }

    @Test
    void acceptsTheChecksumInUpperCase() throws Exception {
        byte[] bytes = content(1000);
        payload.set(bytes);

        DownloadResult result = service.download(asset(bytes, sha256(bytes).toUpperCase()), dir, null, null);

        assertInstanceOf(DownloadResult.Downloaded.class, result);
    }

    @Test
    void deletesTheFileWhenTheChecksumDoesNotMatch() throws Exception {
        byte[] bytes = content(5000);
        payload.set(bytes);

        DownloadResult result = service.download(asset(bytes, sha256(new byte[] {1, 2, 3})), dir, null, null);

        assertEquals(Reason.CHECKSUM_MISMATCH, assertInstanceOf(DownloadResult.Failed.class, result).reason());
        assertFalse(Files.exists(dir.resolve(NAME)));
        assertFalse(Files.exists(dir.resolve(NAME + ".part")));
    }

    @Test
    void refusesAnAssetWithoutPublishedChecksum() {
        byte[] bytes = content(100);
        payload.set(bytes);

        DownloadResult result = service.download(asset(bytes, null), dir, null, null);

        assertEquals(Reason.NO_CHECKSUM, assertInstanceOf(DownloadResult.Failed.class, result).reason());
        assertEquals(0, requests.get(), "no descarga nada");
    }

    @Test
    void refusesAnAssetNameThatIsNotAPlainFileName() throws Exception {
        byte[] bytes = content(100);
        for (String name : List.of("../evil.msi", "sub/evil.msi", "..\\evil.msi", "C:evil.msi", ".hidden.msi")) {
            ReleaseAsset asset = new ReleaseAsset(name, bytes.length, assetUri(), Optional.of(sha256(bytes)));

            DownloadResult result = service.download(asset, dir, null, null);

            assertEquals(Reason.INVALID_ASSET, assertInstanceOf(DownloadResult.Failed.class, result).reason(), name);
        }
        assertEquals(0, requests.get());
    }

    @Test
    void cancellingStopsAndDeletesThePartialFile() throws Exception {
        byte[] bytes = content(4 * 1024 * 1024);
        payload.set(bytes);
        AtomicInteger reports = new AtomicInteger();

        DownloadResult result = service.download(asset(bytes, sha256(bytes)), dir,
            (done, total) -> reports.incrementAndGet(), () -> reports.get() >= 2);

        assertInstanceOf(DownloadResult.Cancelled.class, result);
        assertFalse(Files.exists(dir.resolve(NAME)));
        assertFalse(Files.exists(dir.resolve(NAME + ".part")));
    }

    @Test
    void reportsHttpErrors() throws Exception {
        byte[] bytes = content(100);
        status.set(404);

        DownloadResult result = service.download(asset(bytes, sha256(bytes)), dir, null, null);

        DownloadResult.Failed failed = assertInstanceOf(DownloadResult.Failed.class, result);
        assertEquals(Reason.HTTP_ERROR, failed.reason());
        assertEquals("HTTP 404", failed.detail());
        assertFalse(Files.exists(dir.resolve(NAME + ".part")));
    }

    @Test
    void detectsATruncatedDownload() throws Exception {
        byte[] bytes = content(2000);
        payload.set(java.util.Arrays.copyOf(bytes, 1500));
        ReleaseAsset asset = new ReleaseAsset(NAME, bytes.length, assetUri(), Optional.of(sha256(bytes)));

        DownloadResult result = service.download(asset, dir, null, null);

        assertEquals(Reason.SIZE_MISMATCH, assertInstanceOf(DownloadResult.Failed.class, result).reason());
        assertFalse(Files.exists(dir.resolve(NAME + ".part")));
    }

    @Test
    void reusesAVerifiedFileFromAnEarlierAttempt() throws Exception {
        byte[] bytes = content(2048);
        Files.write(dir.resolve(NAME), bytes);

        DownloadResult result = service.download(asset(bytes, sha256(bytes)), dir, null, null);

        assertEquals(dir.resolve(NAME), assertInstanceOf(DownloadResult.Downloaded.class, result).file());
        assertEquals(0, requests.get());
    }

    @Test
    void replacesAStaleFileThatNoLongerMatches() throws Exception {
        byte[] bytes = content(2048);
        payload.set(bytes);
        Files.write(dir.resolve(NAME), new byte[] {9, 9, 9});
        Files.write(dir.resolve(NAME + ".part"), new byte[] {8, 8});

        DownloadResult result = service.download(asset(bytes, sha256(bytes)), dir, null, null);

        Path file = assertInstanceOf(DownloadResult.Downloaded.class, result).file();
        assertEquals(sha256(bytes), sha256(Files.readAllBytes(file)));
        assertEquals(1, requests.get());
    }

    @Test
    void reportsANetworkFailureWhenTheServerIsUnreachable() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        byte[] bytes = content(10);
        ReleaseAsset asset = new ReleaseAsset(NAME, bytes.length,
            URI.create("http://127.0.0.1:" + port + "/asset"), Optional.of(sha256(bytes)));

        DownloadResult result = service.download(asset, dir, null, null);

        assertEquals(Reason.NETWORK, assertInstanceOf(DownloadResult.Failed.class, result).reason());
    }

    @Test
    void reportsAnIoErrorWhenTheTargetFolderCannotBeCreated() throws Exception {
        byte[] bytes = content(10);
        Path notADirectory = Files.writeString(dir.resolve("fichero"), "x");

        DownloadResult result = service.download(asset(bytes, sha256(bytes)), notADirectory.resolve("sub"), null, null);

        assertEquals(Reason.IO, assertInstanceOf(DownloadResult.Failed.class, result).reason());
    }

    @Test
    void defaultDownloadDirLivesInTheTempFolder() {
        Path expected = Path.of(System.getProperty("java.io.tmpdir"), "samaruc-updates");
        assertEquals(expected, UpdateDownloadService.defaultDownloadDir());
    }
}
