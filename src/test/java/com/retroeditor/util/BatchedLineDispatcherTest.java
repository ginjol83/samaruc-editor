package com.retroeditor.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

class BatchedLineDispatcherTest {

    /** Ejecutor manual que imita la cola de eventos de JavaFX. */
    private static final class ManualExecutor implements java.util.concurrent.Executor {
        final Queue<Runnable> tasks = new ArrayDeque<>();

        @Override
        public synchronized void execute(Runnable command) {
            tasks.add(command);
        }

        synchronized Runnable poll() {
            return tasks.poll();
        }

        synchronized int size() {
            return tasks.size();
        }

        void runAll() {
            Runnable task;
            while ((task = poll()) != null) {
                task.run();
            }
        }
    }

    @Test
    void schedulesASingleFlushForManyLines() {
        ManualExecutor executor = new ManualExecutor();
        List<List<String>> batches = new ArrayList<>();
        BatchedLineDispatcher dispatcher = new BatchedLineDispatcher(executor, batches::add);

        for (int i = 0; i < 500; i++) {
            dispatcher.submit("line " + i);
        }

        assertEquals(1, executor.size());
        executor.runAll();
        assertEquals(1, batches.size());
        assertEquals(500, batches.get(0).size());
        assertEquals("line 0", batches.get(0).get(0));
        assertEquals("line 499", batches.get(0).get(499));
        assertFalse(dispatcher.hasPending());
    }

    @Test
    void splitsLargeBacklogsIntoBoundedBatchesInOrder() {
        ManualExecutor executor = new ManualExecutor();
        List<List<String>> batches = new ArrayList<>();
        BatchedLineDispatcher dispatcher = new BatchedLineDispatcher(executor, batches::add, 3);

        for (int i = 0; i < 7; i++) {
            dispatcher.submit(String.valueOf(i));
        }
        executor.runAll();

        assertEquals(List.of(List.of("0", "1", "2"), List.of("3", "4", "5"), List.of("6")), batches);
    }

    @Test
    void linesSubmittedDuringDeliveryAreFlushedLater() {
        ManualExecutor executor = new ManualExecutor();
        List<List<String>> batches = new ArrayList<>();
        BatchedLineDispatcher[] holder = new BatchedLineDispatcher[1];
        holder[0] = new BatchedLineDispatcher(executor, batch -> {
            batches.add(batch);
            if (batches.size() == 1) {
                holder[0].submit("late");
            }
        });

        holder[0].submit("first");
        executor.runAll();

        assertEquals(List.of(List.of("first"), List.of("late")), batches);
    }

    @Test
    void drainNowDeliversPendingLinesImmediately() {
        ManualExecutor executor = new ManualExecutor();
        List<String> delivered = new ArrayList<>();
        BatchedLineDispatcher dispatcher = new BatchedLineDispatcher(executor, delivered::addAll, 2);

        dispatcher.submit("a");
        dispatcher.submit("b");
        dispatcher.submit("c");
        dispatcher.drainNow();

        assertEquals(List.of("a", "b", "c"), delivered);
        executor.runAll();
        assertEquals(List.of("a", "b", "c"), delivered);
    }

    @Test
    void nullLinesBecomeEmpty() {
        ManualExecutor executor = new ManualExecutor();
        List<String> delivered = new ArrayList<>();
        BatchedLineDispatcher dispatcher = new BatchedLineDispatcher(executor, delivered::addAll);

        dispatcher.submit(null);
        executor.runAll();

        assertEquals(List.of(""), delivered);
    }

    @Test
    void rejectsNonPositiveBatchSize() {
        assertThrows(IllegalArgumentException.class,
            () -> new BatchedLineDispatcher(Runnable::run, lines -> { }, 0));
    }

    @Test
    void deliversEveryLineInOrderWithConcurrentProducer() throws Exception {
        ExecutorService uiThread = Executors.newSingleThreadExecutor();
        List<String> delivered = Collections.synchronizedList(new ArrayList<>());
        BatchedLineDispatcher dispatcher = new BatchedLineDispatcher(uiThread, delivered::addAll, 50);
        int total = 20_000;

        CountDownLatch produced = new CountDownLatch(1);
        Thread producer = new Thread(() -> {
            for (int i = 0; i < total; i++) {
                dispatcher.submit(String.valueOf(i));
            }
            produced.countDown();
        });
        producer.start();
        assertTrue(produced.await(10, TimeUnit.SECONDS));

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (delivered.size() < total && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        uiThread.shutdown();
        assertTrue(uiThread.awaitTermination(5, TimeUnit.SECONDS));

        assertEquals(total, delivered.size());
        for (int i = 0; i < total; i++) {
            assertEquals(String.valueOf(i), delivered.get(i));
        }
    }
}
