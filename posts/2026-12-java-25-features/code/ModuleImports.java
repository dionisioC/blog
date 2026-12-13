import module java.base;      // java.util, java.time, java.util.stream, java.nio.file, ...
import module java.net.http;  // java.net.http.HttpClient and friends

public class ModuleImports {
    public static void main(String[] args) {
        List<String> modules = Stream.of("java.base", "java.net.http").toList();
        Duration timeout = Duration.ofSeconds(5);
        HttpClient client = HttpClient.newBuilder().connectTimeout(timeout).build();
        System.out.println(modules + " -> " + client.connectTimeout().orElseThrow());
    }
}
