import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// A small program that touches many JDK classes at startup, as a real service does.
public class App {
    record Order(String id, String customer, double total, LocalDate date) {}

    public static void main(String[] args) {
        Logger log = Logger.getLogger("app");
        Pattern idFormat = Pattern.compile("ORD-\\d{4}");
        List<Order> orders = List.of(
                new Order("ORD-0001", "ada", 32.00, LocalDate.of(2026, 11, 2)),
                new Order("ORD-0002", "linus", 12.50, LocalDate.of(2026, 11, 9)),
                new Order("ORD-0003", "ada", 99.99, LocalDate.of(2026, 11, 20)));

        Map<String, Double> perCustomer = orders.stream()
                .filter(o -> idFormat.matcher(o.id()).matches())
                .collect(Collectors.groupingBy(Order::customer, Collectors.summingDouble(Order::total)));

        var format = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
        Order latest = orders.stream().max(Comparator.comparing(Order::date)).orElseThrow();

        HttpRequest request = HttpRequest.newBuilder(URI.create("https://example.com/orders"))
                .timeout(Duration.ofSeconds(2)).build();
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

        log.fine(() -> "built " + request + " with " + client);
        System.out.println(String.format(Locale.ENGLISH, "totals %s, latest order %s on %s",
                perCustomer, latest.id(), latest.date().format(format)));
    }
}
