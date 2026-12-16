package com.retroeditor.service.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** DapClient contra un adaptador falso conectado por tuberías. */
class DapClientTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final BlockingQueue<JsonNode> events = new LinkedBlockingQueue<>();
    private final CountDownLatch closed = new CountDownLatch(1);
    private PipedOutputStream toClient;
    private InputStream fromClient;
    private DapClient client;

    @BeforeEach
    void connect() throws IOException {
        PipedInputStream clientIn = new PipedInputStream(1 << 16);
        toClient = new PipedOutputStream(clientIn);
        PipedInputStream serverIn = new PipedInputStream(1 << 16);
        OutputStream clientOut = new PipedOutputStream(serverIn);
        fromClient = serverIn;
        client = new DapClient(clientIn, clientOut, () -> { clientIn.close(); clientOut.close(); },
            events::add, closed::countDown);
    }

    @AfterEach
    void close() {
        client.close();
    }

    /** Lee una petición del cliente como haría el adaptador. */
    private JsonNode readRequest() throws IOException {
        StringBuilder header = new StringBuilder();
        while (!header.toString().endsWith("\r\n\r\n")) header.append((char) fromClient.read());
        int length = Integer.parseInt(header.toString().replaceAll("(?s).*Content-Length: (\\d+).*", "$1"));
        return mapper.readTree(fromClient.readNBytes(length));
    }

    private void send(String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream message = new ByteArrayOutputStream();
        message.write(("Content-Length: " + body.length + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        message.write(body);
        toClient.write(message.toByteArray());
        toClient.flush();
    }

    @Test
    void requestIsFramedAndCompletedWithTheBodyOfItsResponse() throws Exception {
        var args = client.arguments();
        args.put("threadId", 1);
        var future = client.request("stackTrace", args);

        JsonNode request = readRequest();
        assertEquals("request", request.path("type").asText());
        assertEquals("stackTrace", request.path("command").asText());
        assertEquals(1, request.path("arguments").path("threadId").asInt());

        // Antes, un evento y la respuesta de otra petición que no existe: no la confunde.
        send("{\"type\":\"event\",\"event\":\"output\",\"seq\":1,\"body\":{\"output\":\"hola\"}}");
        send("{\"type\":\"response\",\"request_seq\":99,\"success\":true,\"command\":\"x\"}");
        send("{\"type\":\"response\",\"request_seq\":" + request.path("seq").asInt()
            + ",\"success\":true,\"command\":\"stackTrace\",\"body\":{\"totalFrames\":2}}");

        assertEquals(2, future.get(5, TimeUnit.SECONDS).path("totalFrames").asInt());
        assertEquals("hola", events.poll(5, TimeUnit.SECONDS).path("body").path("output").asText());
    }

    @Test
    void unsuccessfulResponseFailsTheRequest() throws Exception {
        var future = client.request("evaluate", null);
        JsonNode request = readRequest();
        send("{\"type\":\"response\",\"request_seq\":" + request.path("seq").asInt()
            + ",\"success\":false,\"command\":\"evaluate\",\"message\":\"no existe\"}");
        ExecutionException error = assertThrows(ExecutionException.class, () -> future.get(5, TimeUnit.SECONDS));
        assertInstanceOf(DapClient.DapException.class, error.getCause());
        assertEquals("evaluate: no existe", error.getCause().getMessage());
    }

    @Test
    void closingTheConnectionFailsPendingRequestsAndNotifies() throws Exception {
        var future = client.request("continue", null);
        readRequest();
        toClient.close();
        assertTrue(closed.await(5, TimeUnit.SECONDS));
        ExecutionException error = assertThrows(ExecutionException.class, () -> future.get(5, TimeUnit.SECONDS));
        assertInstanceOf(DapClient.DapException.class, error.getCause());
        assertTrue(client.isClosed());
        assertTrue(client.request("next", null).isCompletedExceptionally());
    }
}
