package com.retroeditor.service.debug;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Cliente del Debug Adapter Protocol: mensajes JSON con cabecera {@code Content-Length}.
 * Cada petición devuelve un futuro que se completa con el {@code body} de su respuesta (o
 * falla con {@link DapException} si el adaptador responde {@code success: false}). Los eventos
 * llegan a {@code onEvent} desde el hilo lector, que no es el de JavaFX.
 */
public final class DapClient implements Closeable {

    /** Con {@code -Dsamaruc.dap.trace=true} se escriben en stderr los mensajes enviados y recibidos. */
    private static final boolean TRACE = Boolean.getBoolean("samaruc.dap.trace");

    private final ObjectMapper mapper = new ObjectMapper();
    private final InputStream in;
    private final OutputStream out;
    private final Closeable resource;
    private final AtomicInteger seq = new AtomicInteger();
    private final Map<Integer, CompletableFuture<JsonNode>> pending = new ConcurrentHashMap<>();
    private final Consumer<JsonNode> onEvent;
    private final Runnable onClosed;
    private final Thread reader;
    private volatile boolean closed;

    /** Error de una petición: el adaptador respondió {@code success: false} o se cerró la conexión. */
    public static final class DapException extends RuntimeException {
        public DapException(String message) {
            super(message);
        }
    }

    public DapClient(InputStream in, OutputStream out, Closeable resource,
                     Consumer<JsonNode> onEvent, Runnable onClosed) {
        this.in = new BufferedInputStream(in);
        this.out = out;
        this.resource = resource;
        this.onEvent = onEvent != null ? onEvent : event -> { };
        this.onClosed = onClosed != null ? onClosed : () -> { };
        this.reader = new Thread(this::readLoop, "dap-reader");
        this.reader.setDaemon(true);
        this.reader.start();
    }

    /** Conecta por TCP. */
    public static DapClient connect(String host, int port, int timeoutMillis,
                                    Consumer<JsonNode> onEvent, Runnable onClosed) throws IOException {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), timeoutMillis);
        socket.setTcpNoDelay(true);
        return new DapClient(socket.getInputStream(), socket.getOutputStream(), socket, onEvent, onClosed);
    }

    /** Envía {@code command} con {@code arguments} (puede ser null). */
    public CompletableFuture<JsonNode> request(String command, ObjectNode arguments) {
        CompletableFuture<JsonNode> future = new CompletableFuture<>();
        if (closed) {
            future.completeExceptionally(new DapException("Conexión de depuración cerrada"));
            return future;
        }
        int id = seq.incrementAndGet();
        ObjectNode message = mapper.createObjectNode();
        message.put("seq", id);
        message.put("type", "request");
        message.put("command", command);
        message.set("arguments", arguments != null ? arguments : mapper.createObjectNode());
        pending.put(id, future);
        try {
            byte[] body = mapper.writeValueAsBytes(message);
            if (TRACE) System.err.println("DAP -> " + message);
            synchronized (out) {
                out.write(("Content-Length: " + body.length + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                out.write(body);
                out.flush();
            }
        } catch (IOException e) {
            pending.remove(id);
            future.completeExceptionally(e);
        }
        return future;
    }

    public ObjectNode arguments() {
        return mapper.createObjectNode();
    }

    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        try {
            resource.close();
        } catch (IOException ignored) {
            // ya cerrado
        }
        failPending();
    }

    private void readLoop() {
        try {
            while (!closed) {
                JsonNode message = mapper.readTree(readMessage());
                if (TRACE) System.err.println("DAP <- " + message);
                String type = message.path("type").asText();
                if ("response".equals(type)) {
                    CompletableFuture<JsonNode> future = pending.remove(message.path("request_seq").asInt());
                    if (future == null) continue;
                    if (message.path("success").asBoolean(false)) {
                        future.complete(message.path("body"));
                    } else {
                        String error = message.path("message").asText("");
                        future.completeExceptionally(new DapException(
                            message.path("command").asText() + (error.isEmpty() ? " falló" : ": " + error)));
                    }
                } else if ("event".equals(type)) {
                    onEvent.accept(message);
                }
            }
        } catch (IOException | RuntimeException e) {
            // conexión cerrada o mensaje ilegible: se termina la sesión
        } finally {
            closed = true;
            failPending();
            onClosed.run();
        }
    }

    private byte[] readMessage() throws IOException {
        int length = -1;
        String line;
        while (!(line = readHeaderLine()).isEmpty()) {
            int colon = line.indexOf(':');
            if (colon > 0 && line.substring(0, colon).trim().equalsIgnoreCase("Content-Length")) {
                length = Integer.parseInt(line.substring(colon + 1).trim());
            }
        }
        if (length < 0) throw new IOException("Mensaje DAP sin Content-Length");
        byte[] body = in.readNBytes(length);
        if (body.length < length) throw new EOFException();
        return body;
    }

    private String readHeaderLine() throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') line.write(b);
        }
        if (b == -1) throw new EOFException();
        return line.toString(StandardCharsets.US_ASCII);
    }

    private void failPending() {
        for (CompletableFuture<JsonNode> future : pending.values()) {
            future.completeExceptionally(new DapException("Conexión de depuración cerrada"));
        }
        pending.clear();
    }
}
