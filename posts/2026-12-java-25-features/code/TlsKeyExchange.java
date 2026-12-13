import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

// Cloudflare's trace page reports, among other things, the TLS key exchange the client used.
void main() throws Exception {
    var request = HttpRequest.newBuilder(URI.create("https://www.cloudflare.com/cdn-cgi/trace")).build();
    String body = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).body();
    body.lines()
            .filter(line -> line.startsWith("tls=") || line.startsWith("kex="))
            .forEach(IO::println);
}
