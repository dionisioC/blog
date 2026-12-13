import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.StructuredTaskScope.Joiner;
import java.util.concurrent.StructuredTaskScope.Subtask;

void main() throws InterruptedException {
    // 1. Fork two subtasks, wait for both.
    try (var scope = StructuredTaskScope.open()) {
        Subtask<String> user = scope.fork(() -> slow("user Ada", 100));
        Subtask<Integer> orders = scope.fork(() -> slow(3, 150));
        scope.join();
        IO.println("1. " + user.get() + " has " + orders.get() + " orders");
    }

    // 2. One subtask fails: the scope cancels the other one and join() throws.
    try (var scope = StructuredTaskScope.open()) {
        scope.fork(() -> slow("user Ada", 2_000));
        scope.fork(() -> fail("orders service is down", 100));
        scope.join();
    } catch (StructuredTaskScope.FailedException e) {
        IO.println("2. failed: " + e.getCause().getMessage());
    }

    // 3. Race two mirrors, keep the first success, cancel the loser.
    String winner;
    try (var scope = StructuredTaskScope.open(Joiner.<String>anySuccessfulResultOrThrow())) {
        scope.fork(() -> slow("mirror-eu", 300));
        scope.fork(() -> slow("mirror-us", 100));
        winner = scope.join();
    }
    IO.println("3. winner: " + winner);

    // 4. A deadline for the whole scope.
    try (var scope = StructuredTaskScope.open(Joiner.<String>awaitAll(),
            cfg -> cfg.withTimeout(Duration.ofMillis(200)))) {
        scope.fork(() -> slow("report", 5_000));
        scope.join();
    } catch (StructuredTaskScope.TimeoutException e) {
        IO.println("4. timed out after 200 ms");
    }
}

<T> T slow(T value, long millis) throws InterruptedException {
    try {
        Thread.sleep(millis);
        return value;
    } catch (InterruptedException e) {
        IO.println("   canceled: " + value);
        throw e;
    }
}

<T> T fail(String message, long millis) throws InterruptedException {
    Thread.sleep(millis);
    throw new IllegalStateException(message);
}
