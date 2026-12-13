record Order(String id, String customer, double total) {}

void main() {
    List<Order> orders = List.of(
            new Order("ORD-1", "ada", 32.00),
            new Order("ORD-2", "linus", 12.50));

    // A pattern that only needs some of the record's components
    for (Order order : orders) {
        String text = switch (order) {
            case Order(String id, _, double total) when total > 20 -> id + " is a big order";
            case Order(String id, _, _) -> id + " is a small order";
        };
        IO.println(text);
    }

    // A lambda parameter and a caught exception you don't use
    Map<String, Integer> stock = Map.of("book", 3);
    stock.forEach((_, count) -> IO.println("in stock: " + count));
    try {
        Integer.parseInt("not a number");
    } catch (NumberFormatException _) {
        IO.println("not a number, using 0");
    }
}
