package com.orbit.service;

import javafx.concurrent.Task;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Runs slow work (network, database) on a background thread, then hands the result
 * back to the JavaFX thread.
 *
 * <p><b>Why:</b> JavaFX draws the window on ONE thread, the "Application Thread".
 * If we call the network there, the whole window freezes until the answer arrives.
 *
 * <p><b>Java concepts:</b>
 * <ul>
 *   <li>{@link Task}: JavaFX's unit of background work. {@code call()} runs on the
 *       worker thread, but {@code setOnSucceeded / setOnFailed} run on the JavaFX thread,
 *       so the callbacks can safely touch the UI.</li>
 *   <li>{@link ExecutorService}: a thread pool; threads are reused instead of created each time.
 *       They are <i>daemon</i> threads so they never keep the application alive.</li>
 *   <li>Generics ({@code <T>}) and functional interfaces ({@link Callable}, {@link Consumer}).</li>
 * </ul>
 */
public final class Background {

    private static final ExecutorService POOL = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "orbit-background");
        thread.setDaemon(true);
        return thread;
    });

    private Background() {
    }

    /**
     * @param work      the slow job; runs on a worker thread and may throw
     * @param onSuccess receives the result, on the JavaFX thread
     * @param onError   receives the exception, on the JavaFX thread
     */
    public static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(event -> onSuccess.accept(task.getValue()));
        task.setOnFailed(event -> onError.accept(task.getException()));
        POOL.execute(task);
    }
}
