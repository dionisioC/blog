import java.util.stream.Gatherer;
import java.util.stream.Gatherers;

void main() {
    List<Integer> prices = List.of(10, 12, 11, 15, 14, 18, 20);

    // Built-in gatherers: fixed and sliding windows, a running total
    IO.println(prices.stream().gather(Gatherers.windowFixed(3)).toList());
    IO.println(prices.stream().gather(Gatherers.windowSliding(3)).toList());
    IO.println(prices.stream().gather(Gatherers.scan(() -> 0, Integer::sum)).toList());

    // A gatherer of your own: keep only the values higher than every value before them
    IO.println(prices.stream().gather(newHighs()).toList());

    // Up to 4 slow calls at a time, on virtual threads, results still in order
    long start = System.nanoTime();
    List<String> quotes = Stream.of("sku-1", "sku-2", "sku-3", "sku-4", "sku-5", "sku-6", "sku-7", "sku-8")
            .gather(Gatherers.mapConcurrent(4, sku -> slowQuote(sku)))
            .toList();
    long tenths = (System.nanoTime() - start) / 100_000_000;
    IO.println(quotes + " in about " + tenths * 100 + " ms");
}

String slowQuote(String sku) {
    try {
        Thread.sleep(100); // a remote call
    } catch (InterruptedException e) {
        throw new IllegalStateException(e);
    }
    return sku + "=9.99";
}

Gatherer<Integer, ?, Integer> newHighs() {
    return Gatherer.ofSequential(
            () -> new int[] {Integer.MIN_VALUE},          // state: the highest value so far
            (highest, price, downstream) -> {
                if (price > highest[0]) {
                    highest[0] = price;
                    return downstream.push(price);        // emit it
                }
                return true;                              // skip it, keep going
            });
}
