class Shape {
    String describe() { return "a shape"; }
}

class Circle extends Shape {
    private final double radius;

    Circle(double radius) {
        this.radius = radius;              // OK: assigning a field of this class
        System.out.println(describe());    // not OK: calls a method on the object being built
        super();
    }
}
