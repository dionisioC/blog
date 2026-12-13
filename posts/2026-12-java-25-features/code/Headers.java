import java.lang.management.ManagementFactory;
import javax.management.ObjectName;

public class Headers {
    record Point(int x, int y) {}

    public static void main(String[] args) throws Exception {
        Point[] points = new Point[1_000_000];
        for (int i = 0; i < points.length; i++) {
            points[i] = new Point(i, -i);
        }

        // Same data as `jcmd <pid> GC.class_histogram`, asked from inside the JVM
        String histogram = (String) ManagementFactory.getPlatformMBeanServer().invoke(
                new ObjectName("com.sun.management:type=DiagnosticCommand"),
                "gcClassHistogram", new Object[] {null}, new String[] {String[].class.getName()});

        histogram.lines()
                .filter(line -> line.endsWith("Headers$Point"))
                .forEach(line -> {
                    String[] f = line.trim().split("\\s+");
                    long instances = Long.parseLong(f[1]), bytes = Long.parseLong(f[2]);
                    System.out.printf("%,d points use %,d bytes: %d bytes each%n",
                            instances, bytes, bytes / instances);
                });
        java.lang.ref.Reference.reachabilityFence(points); // keep the points alive until here
    }
}
