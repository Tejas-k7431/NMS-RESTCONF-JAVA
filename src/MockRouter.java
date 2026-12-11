import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

public class MockRouter {
    private static final String BASE = "/restconf/data/demo-interfaces:interfaces";
    private static final String NS = "urn:example:demo-interfaces";
    private static final String RESTCONF_NS = "urn:ietf:params:xml:ns:yang:ietf-restconf";
    private static final int PORT = Integer.getInteger("restconf.port", 8085);

    private static String interfaceName;
    private static String description;

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", PORT), 0);
        server.createContext("/restconf/data/", MockRouter::handle);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();

        System.out.println("Educational RESTCONF-style mock router");
        System.out.println("Listening at http://127.0.0.1:" + PORT);
        System.out.println("In-memory configuration only. Press Ctrl+C to stop.");
    }

    private static synchronized void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        int status;
        String response = "";
        String location = null;

        try {
            if (path.equals(BASE)) {
                switch (method) {
                    case "GET" -> {
                        status = 200;
                        response = collectionXml();
                    }
                    case "POST" -> {
                        String body = readBody(exchange);
                        String[] values = parseInterface(body);
                        if (interfaceName != null) {
                            status = 409;
                            response = errorXml("data-exists", "An interface with this key already exists.");
                        } else {
                            interfaceName = values[0];
                            description = values[1];
                            status = 201;
                            location = BASE + "/interface=" + interfaceName;
                        }
                    }
                    default -> {
                        status = 405;
                        response = errorXml("operation-not-supported", "Method not supported for collection.");
                    }
                }
            } else if (path.startsWith(BASE + "/interface=")) {
                String suffix = path.substring((BASE + "/interface=").length());
                if (suffix.endsWith("/description")) {
                    String requestedName = suffix.substring(0, suffix.length() - "/description".length());
                    if (!"PUT".equals(method)) {
                        status = 405;
                        response = errorXml("operation-not-supported", "Only PUT is supported for description.");
                    } else if (interfaceName == null || !interfaceName.equals(requestedName)) {
                        status = 404;
                        response = errorXml("data-missing", "Interface does not exist.");
                    } else {
                        description = parseDescription(readBody(exchange));
                        status = 204;
                    }
                } else {
                    String requestedName = suffix;
                    if ("GET".equals(method)) {
                        if (interfaceName == null || !interfaceName.equals(requestedName)) {
                            status = 404;
                            response = errorXml("data-missing", "Interface does not exist.");
                        } else {
                            status = 200;
                            response = interfaceXml();
                        }
                    } else if ("DELETE".equals(method)) {
                        if (interfaceName == null || !interfaceName.equals(requestedName)) {
                            status = 404;
                            response = errorXml("data-missing", "Interface does not exist.");
                        } else {
                            interfaceName = null;
                            description = null;
                            status = 204;
                        }
                    } else {
                        status = 405;
                        response = errorXml("operation-not-supported", "Method not supported for interface.");
                    }
                }
            } else {
                status = 404;
                response = errorXml("data-missing", "Unknown resource path.");
            }
        } catch (IllegalArgumentException ex) {
            status = 400;
            response = errorXml("invalid-value", ex.getMessage());
        } catch (Exception ex) {
            status = 400;
            response = errorXml("malformed-message", "Request XML could not be processed.");
        }

        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        if (location != null) exchange.getResponseHeaders().set("Location", location);
        if (!response.isEmpty()) {
            exchange.getResponseHeaders().set("Content-Type", "application/yang-data+xml; charset=utf-8");
        }
        System.out.println(method + " " + path + " -> " + status);
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        if (status == 204) {
            exchange.sendResponseHeaders(status, -1);
        } else {
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
        exchange.close();
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readNBytes(16_385);
        if (bytes.length > 16_384) throw new IllegalArgumentException("Request body exceeds 16 KB.");
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static String[] parseInterface(String xml) throws Exception {
        Document doc = parseXml(xml);
        NodeList names = doc.getElementsByTagNameNS(NS, "name");
        NodeList descriptions = doc.getElementsByTagNameNS(NS, "description");
        if (names.getLength() != 1 || descriptions.getLength() != 1) {
            throw new IllegalArgumentException("POST requires one name and one description element.");
        }
        String name = names.item(0).getTextContent().trim();
        String desc = descriptions.item(0).getTextContent().trim();
        if (!name.matches("[A-Za-z0-9_.-]{1,64}")) {
            throw new IllegalArgumentException("Interface name must contain 1-64 letters, digits, dot, underscore or hyphen.");
        }
        return new String[]{name, desc};
    }

    private static String parseDescription(String xml) throws Exception {
        Document doc = parseXml(xml);
        NodeList nodes = doc.getElementsByTagNameNS(NS, "description");
        if (nodes.getLength() != 1) throw new IllegalArgumentException("PUT requires one description element.");
        return nodes.item(0).getTextContent().trim();
    }

    private static Document parseXml(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        return factory.newDocumentBuilder().parse(
                new org.xml.sax.InputSource(new java.io.StringReader(xml)));
    }

    private static String collectionXml() {
        if (interfaceName == null) {
            return "<interfaces xmlns=\"" + NS + "\"></interfaces>";
        }
        return "<interfaces xmlns=\"" + NS + "\">" + interfaceXmlContent() + "</interfaces>";
    }

    private static String interfaceXml() {
        return "<interface xmlns=\"" + NS + "\">" + interfaceXmlContent() + "</interface>";
    }

    private static String interfaceXmlContent() {
        return "<name>" + escapeXml(interfaceName) + "</name><description>"
                + escapeXml(description) + "</description>";
    }

    private static String errorXml(String tag, String message) {
        return "<errors xmlns=\"" + RESTCONF_NS + "\"><error><error-type>protocol</error-type>"
                + "<error-tag>" + tag + "</error-tag><error-message>"
                + escapeXml(message) + "</error-message></error></errors>";
    }

    private static String escapeXml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
