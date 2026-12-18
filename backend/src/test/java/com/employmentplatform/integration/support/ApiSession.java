package com.employmentplatform.integration.support;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

public final class ApiSession {

    public static final String CV = "%PDF-1.7 test fixture";

    private final URI origin;
    private final JsonMapper json;
    private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager())
            .connectTimeout(Duration.ofSeconds(5)).build();
    private String csrfHeader;
    private String csrfToken;

    public ApiSession(int port, JsonMapper json) {
        origin = URI.create("http://localhost:" + port);
        this.json = json;
    }

    public void csrf() {
        JsonNode response = get("/api/auth/csrf");
        csrfHeader = response.required("headerName").asString();
        csrfToken = response.required("token").asString();
    }

    public void login(String email, String password) {
        csrf();
        request("POST", "/api/auth/login", "email=" + email + "&password=" + password,
                "application/x-www-form-urlencoded", Map.of(), 204);
        csrf();
    }

    public JsonNode get(String path) {
        return get(path, Map.of(), 200);
    }

    public JsonNode get(String path, Map<String, String> headers, int expected) {
        return request("GET", path, null, null, headers, expected);
    }

    public JsonNode post(String path, Object body, int expected) {
        return post(path, body, Map.of(), expected);
    }

    public JsonNode post(String path, Object body, Map<String, String> headers, int expected) {
        return request("POST", path, json.writeValueAsString(body), "application/json", headers, expected);
    }

    public JsonNode put(String path, Object body, int expected) {
        return request("PUT", path, json.writeValueAsString(body), "application/json", Map.of(), expected);
    }

    public JsonNode upload(Object intake, int expected) {
        return upload(intake, CV, expected);
    }

    public JsonNode upload(Object intake, String cv, int expected) {
        String boundary = UUID.randomUUID().toString();
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"application\"\r\n"
                + "Content-Type: application/json\r\n\r\n" + json.writeValueAsString(intake) + "\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"cv\"; filename=\"resume.pdf\"\r\n"
                + "Content-Type: application/pdf\r\n\r\n" + cv + "\r\n--" + boundary + "--\r\n";
        return request("POST", "/api/applications", body, "multipart/form-data; boundary=" + boundary, Map.of(), expected);
    }

    public HttpResponse<String> download(String path, Map<String, String> headers, int expected) {
        return send("GET", path, null, null, headers, expected);
    }

    private JsonNode request(String method, String path, String body, String type, Map<String, String> headers, int expected) {
        String response = send(method, path, body, type, headers, expected).body();
        return response.isBlank() ? tools.jackson.databind.node.NullNode.getInstance() : json.readTree(response);
    }

    private HttpResponse<String> send(String method, String path, String body, String type,
                                      Map<String, String> headers, int expected) {
        HttpRequest.Builder request = HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(15))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        headers.forEach(request::header);
        if (type != null) {
            request.header("Content-Type", type);
        }
        if (!method.equals("GET") && csrfToken != null) {
            request.header(csrfHeader, csrfToken);
        }
        try {
            var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertThat(response.statusCode()).as("%s %s returned %s", method, path, response.body()).isEqualTo(expected);
            return response;
        } catch (IOException failure) {
            throw new AssertionError("Request failed for " + path, failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Request interrupted for " + path, failure);
        }
    }
}
