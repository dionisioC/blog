import java.util.concurrent.Executors;

// 100 virtual threads, each sleeping 100 ms while it holds its own lock.
public class Pinning {
    public static void main(String[] args) {
        long start = System.nanoTime();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 100; i++) {
                Object lock = new Object();
                executor.submit(() -> {
                    synchronized (lock) {
                        sleep(100); // a blocking call inside synchronized
                    }
                });
            }
        }
        long millis = (System.nanoTime() - start) / 1_000_000;
        System.out.println("Java " + Runtime.version().feature() + ": took " + (millis / 100) * 100 + " ms");
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
