public class FlexibleConstructors {

    static class Shape {
        Shape() {
            System.out.println("Shape() sees: " + describe());
        }

        String describe() {
            return "a shape";
        }
    }

    // Before Java 25: super() must be the first statement, so the field is still 0.0
    // when Shape's constructor calls the overridden describe().
    static class OldCircle extends Shape {
        private final double radius;

        OldCircle(double radius) {
            super();
            this.radius = radius;
        }

        @Override
        String describe() {
            return "a circle of radius " + radius;
        }
    }

    // Java 25: validate and assign fields first, then call super().
    static class Circle extends Shape {
        private final double radius;

        Circle(double radius) {
            if (radius <= 0) {
                throw new IllegalArgumentException("radius must be positive: " + radius);
            }
            this.radius = radius;
            super();
        }

        @Override
        String describe() {
            return "a circle of radius " + radius;
        }
    }

    public static void main(String[] args) {
        new OldCircle(2.0);
        new Circle(2.0);
        try {
            new Circle(-1);
        } catch (IllegalArgumentException e) {
            System.out.println("rejected before Shape() ran: " + e.getMessage());
        }
    }
}
