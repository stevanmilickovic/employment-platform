package com.employmentplatform.integration.support;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

import com.employmentplatform.integration.configuration.MailpitTestConfiguration;
import com.employmentplatform.integration.configuration.MailpitTestConfiguration.MailpitContainer;
import com.employmentplatform.integration.configuration.PostgresContainerConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.servlet.session.cookie.secure=false", "app.public-base-url=https://frontend.example.test",
        "spring.mail.host=localhost"
})
@Import({PostgresContainerConfiguration.class, MailpitTestConfiguration.class})
public abstract class PlatformWebITSupport {

    protected static final String PASSWORD = "example-test-password";
    protected static final String APPLICATIONS = "/api/admin/applications";
    protected static final String CANDIDATES = "/api/admin/candidates";
    protected static final String EMPLOYERS = "/api/admin/employers";
    protected static final String LISTINGS = "/api/admin/job-listings";

    protected final String suffix = UUID.randomUUID().toString().substring(0, 12);

    @LocalServerPort
    private int port;
    @Autowired
    private JsonMapper json;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private MailpitContainer mailpit;
    @Autowired
    protected JdbcClient jdbc;

    private final HttpClient emailApi = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    protected ApiSession session() {
        return new ApiSession(port, json);
    }

    protected String email(String label) {
        return label + "-" + suffix + "@example.test";
    }

    protected UUID insertAdmin(String email) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO user_account (id, email, password_hash, role, enabled, created_at, updated_at)
                VALUES (?, ?, ?, 'ADMIN', true, now(), now())
                """).params(id, email, passwordEncoder.encode(PASSWORD)).update();
        return id;
    }

    protected ApiSession admin() {
        String address = email("admin");
        insertAdmin(address);
        ApiSession session = session();
        session.login(address, PASSWORD);
        return session;
    }

    protected String catalogId(ApiSession admin, String kind, String query, String name) {
        return entries(admin.get("/api/admin/catalogs/" + kind + "?q=" + url(query)).required("content")).stream()
                .filter(entry -> entry.required("name").asString().equals(name)).findFirst().orElseThrow()
                .required("id").asString();
    }

    protected String employer(ApiSession admin) {
        return admin.post(EMPLOYERS, Map.of("name", "Hotel " + suffix), 201).required("id").asString();
    }

    protected String listing(ApiSession admin, String employer, String position, String label, Map<String, ?> extra) {
        Map<String, Object> details = new HashMap<>(Map.of("title", label + " " + suffix, "description", "Test opening",
                "city", "Budva", "country", "Crna Gora", "headcount", 1));
        details.putAll(extra);
        return admin.post(LISTINGS, Map.of("employerId", employer,
                "listing", Map.of("positionId", position, "details", details)), 201).required("id").asString();
    }

    protected String application(ApiSession applicant, String address, Map<String, ?> extra) {
        Map<String, Object> intake = new HashMap<>(Map.of("name", "Candidate " + suffix,
                "email", address, "phone", "+382 123 456"));
        intake.putAll(extra);
        return applicant.upload(intake, 201).required("id").asString();
    }

    protected void confirm(ApiSession applicant, String address, String expectedId) {
        assertThat(applicant.post("/api/applications/confirm",
                Map.of("token", mailToken(address, "confirm-application")), 200).required("id").asString())
                .isEqualTo(expectedId);
    }

    protected String mailToken(String recipient, String page) {
        Pattern pattern = Pattern.compile(Pattern.quote("/" + page + "#token=") + "([A-Za-z0-9_-]{43})");
        return await().atMost(Duration.ofSeconds(10)).until(() -> {
            String text = latestMail(recipient);
            var matcher = pattern.matcher(text);
            return matcher.find() ? matcher.group(1) : null;
        }, token -> token != null);
    }

    protected String latestMail(String recipient) throws Exception {
        URI uri = URI.create("http://" + mailpit.getHost() + ":" + mailpit.getMappedPort(8025)
                + "/view/latest.txt?query=" + url("to:" + recipient));
        var response = emailApi.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        return response.statusCode() == 404 ? "" : response.body();
    }

    protected int mailpitHttpPort() {
        return mailpit.getMappedPort(8025);
    }

    protected static List<JsonNode> entries(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false).toList();
    }

    protected static String id(JsonNode node) {
        return node.required("id").asString();
    }

    protected static String url(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
