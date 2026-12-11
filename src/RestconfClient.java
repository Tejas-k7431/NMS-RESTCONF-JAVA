import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.xml.sax.InputSource;

public class RestconfClient {
    private static final String BASE = "/restconf/data/demo-interfaces:interfaces";
    private static final String NS = "urn:example:demo-interfaces";
    private static final String XML_TYPE = "application/yang-data+xml";
    private static final String HOST = System.getProperty("restconf.host", "127.0.0.1");
    private static final int PORT = Integer.getInteger("restconf.port", 8085);
    private static final String ROOT = "http://" + HOST + ":" + PORT;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(3)).build();
    private int checks;

    public static void main(String[] args) {
        try {
            new RestconfClient().runDemo();
        } catch (Exception ex) {
            System.err.println("Demo failed: " + ex.getMessage());
            System.err.println("Make sure MockRouter is running in another terminal.");
            System.exit(1);
        }
    }

    private void runDemo() throws Exception {
        System.out.println("RESTCONF-style Java client demonstration");
        System.out.println("Target: " + ROOT);
        System.out.println();

        check("GET initial collection", "GET", BASE, null, 200);
        check("POST create Loopback100", "POST", BASE,
                "<interface xmlns=\"" + NS + "\"><name>Loopback100</name>"
                        + "<description>Created by Java</description></interface>", 201);
        HttpResponse<String> created = send("GET", BASE + "/interface=Loopback100", null);
        verifyStatus("GET created interface", created, 200);
        verifyDescription(created.body(), "Created by Java");

        check("POST duplicate interface", "POST", BASE,
                "<interface xmlns=\"" + NS + "\"><name>Loopback100</name>"
                        + "<description>Duplicate attempt</description></interface>", 409);
        check("PUT update description", "PUT", BASE + "/interface=Loopback100/description",
                "<description xmlns=\"" + NS + "\">Updated by Java</description>", 204);

        HttpResponse<String> updated = send("GET", BASE + "/interface=Loopback100", null);
        verifyStatus("GET updated interface", updated, 200);
        verifyDescription(updated.body(), "Updated by Java");

        check("DELETE Loopback100", "DELETE", BASE + "/interface=Loopback100", null, 204);
        check("GET deleted interface", "GET", BASE + "/interface=Loopback100", null, 404);

        System.out.println();
        System.out.println("PASS: " + checks + " HTTP status checks and 2 XML description checks passed.");
    }

    private void check(String label, String method, String path, String body, int expected)
            throws Exception {
        HttpResponse<String> response = send(method, path, body);
        verifyStatus(label, response, expected);
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(ROOT + path))
                .timeout(java.time.Duration.ofSeconds(5))
                .header("Accept", XML_TYPE);
        if (body != null) {
            builder.header("Content-Type", XML_TYPE);
            builder.method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> response = client.send(builder.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        System.out.println(method + " " + path + " -> HTTP " + response.statusCode());
        if (!response.body().isBlank()) System.out.println("Response: " + response.body());
        return response;
    }

    private void verifyStatus(String label, HttpResponse<String> response, int expected) {
        checks++;
        if (response.statusCode() != expected) {
            throw new IllegalStateException(label + ": expected HTTP " + expected
                    + " but received " + response.statusCode() + ". Body: " + response.body());
        }
        System.out.println("PASS: " + label);
    }

    private void verifyDescription(String xml, String expected) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        Document document = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        NodeList nodes = document.getElementsByTagNameNS(NS, "description");
        if (nodes.getLength() != 1 || !expected.equals(nodes.item(0).getTextContent())) {
            throw new IllegalStateException("Description verification failed. Expected: " + expected);
        }
        checks++;
        System.out.println("PASS: XML description equals \"" + expected + "\"");
    }
}
