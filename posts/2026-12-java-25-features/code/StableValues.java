import java.util.function.Supplier;

class Settings {
    // Like Kotlin's `by lazy`: computed on first use, at most once, then a constant.
    static final Supplier<Map<String, String>> CONFIG = StableValue.supplier(() -> {
        IO.println("   loading config (runs once)");
        return Map.of("currency", "EUR", "region", "eu-west-1");
    });

    // A list whose elements are each computed on first access.
    static final List<String> SQUARES = StableValue.list(5, i -> {
        IO.println("   computing square of " + i);
        return i + "² = " + (i * i);
    });
}

void main() throws InterruptedException {
    IO.println("started, nothing loaded yet");

    // Eight threads race for the config: the supplier still runs exactly once.
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
        for (int i = 0; i < 8; i++) {
            executor.submit(() -> Settings.CONFIG.get().get("currency"));
        }
    }
    IO.println("currency = " + Settings.CONFIG.get().get("currency"));

    IO.println(Settings.SQUARES.get(3));
    IO.println(Settings.SQUARES.get(3));

    // The low-level form: a holder you set yourself, once.
    StableValue<String> owner = StableValue.of();
    IO.println("set? " + owner.isSet());
    owner.trySet("Ada");
    IO.println("second trySet accepted? " + owner.trySet("Linus"));
    IO.println("owner = " + owner.orElseThrow());
}
