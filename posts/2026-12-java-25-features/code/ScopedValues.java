static final ScopedValue<String> REQUEST_ID = ScopedValue.newInstance();

void main() throws Exception {
    ScopedValue.where(REQUEST_ID, "req-42").run(() -> handle());

    String result = ScopedValue.where(REQUEST_ID, "req-43").call(() -> loadOrder());
    IO.println("call() returned " + result);

    IO.println("outside any scope, bound? " + REQUEST_ID.isBound());
    IO.println("orElse gives " + REQUEST_ID.orElse("no-request"));
}

void handle() {
    log("handling the request");
    ScopedValue.where(REQUEST_ID, "req-42/retry").run(() -> log("rebound for a nested call"));
    log("back to the outer binding");
}

String loadOrder() {
    log("loading the order");
    return "order-7";
}

void log(String message) {
    IO.println("[" + REQUEST_ID.get() + "] " + message);
}
