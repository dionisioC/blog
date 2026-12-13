import java.util.List;

/// Money helpers for the checkout.
///
/// Doc comments that start with `///` are written in **Markdown** instead of HTML:
///
/// - `code` spans instead of `{@code ...}`
/// - lists without `<ul>` and `<li>`
/// - links to other code as [List#of()] instead of `{@link List#of()}`
public class Totals {

    private Totals() {}

    /// Adds up the prices, in cents.
    ///
    /// @param prices the prices in cents; an empty list gives `0`
    /// @return the sum of all prices
    public static long sum(List<Long> prices) {
        return prices.stream().mapToLong(Long::longValue).sum();
    }
}
