package com.retroeditor.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Agrupa líneas producidas desde cualquier hilo y las entrega por lotes en un único
 * ejecutor (normalmente {@code Platform::runLater}).
 *
 * <p>En lugar de programar una tarea por línea, solo hay como mucho una tarea de vaciado
 * pendiente a la vez: las líneas que llegan mientras tanto se acumulan y se entregan
 * juntas, en orden de llegada. Así una compilación que vuelca miles de líneas no satura
 * la cola de eventos del hilo de JavaFX.</p>
 */
public final class BatchedLineDispatcher {

    /** Máximo de líneas entregadas por lote, para no bloquear el hilo destino demasiado tiempo. */
    public static final int DEFAULT_MAX_BATCH_SIZE = 2000;

    private final Queue<String> pending = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean flushScheduled = new AtomicBoolean(false);
    private final Executor executor;
    private final Consumer<List<String>> sink;
    private final int maxBatchSize;

    public BatchedLineDispatcher(Executor executor, Consumer<List<String>> sink) {
        this(executor, sink, DEFAULT_MAX_BATCH_SIZE);
    }

    public BatchedLineDispatcher(Executor executor, Consumer<List<String>> sink, int maxBatchSize) {
        this.executor = Objects.requireNonNull(executor, "executor");
        this.sink = Objects.requireNonNull(sink, "sink");
        if (maxBatchSize <= 0) {
            throw new IllegalArgumentException("maxBatchSize debe ser positivo: " + maxBatchSize);
        }
        this.maxBatchSize = maxBatchSize;
    }

    /** Encola una línea y programa un vaciado si no hay ninguno pendiente. Seguro desde cualquier hilo. */
    public void submit(String line) {
        pending.add(line == null ? "" : line);
        scheduleFlushIfNeeded();
    }

    /** Indica si hay líneas encoladas que todavía no se han entregado. */
    public boolean hasPending() {
        return !pending.isEmpty();
    }

    /**
     * Entrega en el hilo actual todas las líneas pendientes. Debe llamarse desde el hilo
     * del ejecutor (por ejemplo, antes de escribir directamente para conservar el orden).
     */
    public void drainNow() {
        List<String> batch;
        while (!(batch = takeBatch()).isEmpty()) {
            sink.accept(batch);
        }
    }

    private void scheduleFlushIfNeeded() {
        if (flushScheduled.compareAndSet(false, true)) {
            executor.execute(this::flush);
        }
    }

    private void flush() {
        List<String> batch = takeBatch();
        // Se libera la marca antes de entregar: lo que llegue durante la entrega
        // programará un nuevo vaciado en lugar de quedarse sin procesar.
        flushScheduled.set(false);
        try {
            if (!batch.isEmpty()) {
                sink.accept(batch);
            }
        } finally {
            if (!pending.isEmpty()) {
                scheduleFlushIfNeeded();
            }
        }
    }

    private List<String> takeBatch() {
        List<String> batch = new ArrayList<>();
        String line;
        while (batch.size() < maxBatchSize && (line = pending.poll()) != null) {
            batch.add(line);
        }
        return batch;
    }
}
