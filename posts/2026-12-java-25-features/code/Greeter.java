String greeting = "Hello";

void main(String[] args) {
    var names = args.length > 0 ? List.of(args) : List.of("world");
    for (String name : names) {
        IO.println(greet(name));
    }
}

String greet(String name) {
    return greeting + ", " + name + "!";
}
