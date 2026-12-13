record Reading(String sensor, double value) {}

void main() {
    // instanceof with a primitive type: true only when the value fits without loss
    for (int value : new int[] {42, 1000}) {
        if (value instanceof byte b) {
            IO.println(value + " fits in a byte: " + b);
        } else {
            IO.println(value + " doesn't fit in a byte (a cast would give " + (byte) value + ")");
        }
    }

    // switch on a double, with a primitive pattern that only matches exact values
    for (double d : new double[] {3.0, 3.5}) {
        String kind = switch (d) {
            case int i -> "whole number " + i;
            case double x -> "fraction " + x;
        };
        IO.println(d + " is a " + kind);
    }

    // primitive patterns inside a record pattern
    for (Reading r : List.of(new Reading("t1", 21.0), new Reading("t2", 21.7))) {
        String text = switch (r) {
            case Reading(String s, int whole) -> s + " reads exactly " + whole;
            case Reading(String s, double v) -> s + " reads " + v;
        };
        IO.println(text);
    }

    // switch on a boolean
    boolean debug = true;
    IO.println(switch (debug) {
        case true -> "debug on";
        case false -> "debug off";
    });
}
