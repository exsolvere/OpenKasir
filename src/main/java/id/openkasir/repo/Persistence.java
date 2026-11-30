package id.openkasir.repo;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Satu thread background untuk operasi file, supaya UI tidak macet (multithreading). */
public final class Persistence {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "openkasir-io");
        t.setDaemon(false);
        return t;
    });

    private Persistence() {}

    public static void submit(Runnable task) {
        EXEC.execute(task);
    }

    /** Menunggu semua penulisan yang antre selesai. */
    public static void flush() {
        try {
            EXEC.submit(() -> {}).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            Thread.currentThread().interrupt();
        }
    }

    public static void shutdown() {
        EXEC.shutdown();
        try {
            EXEC.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
