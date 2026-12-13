package edu.digest.infrai;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class InfraiClient {
    private final HttpClient http;
    private final String baseUrl;
    private final String apiKey;

    public InfraiClient(String baseUrl, String apiKey) {
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
    }

    public String createCron(String cronExpr, String task, String idempotencyKey) {
        String body = "{\"cron_expr\":\"" + json(cronExpr) + "\",\"task\":\"" + json(task) + "\"}";
        // canonical capability: cron.create
        return post("/v1/cron/create", body, idempotencyKey);
    }

    public String createQueue(String name, String idempotencyKey) {
        return post("/v1/queue/create", "{\"name\":\"" + json(name) + "\"}", idempotencyKey);
    }

    public String publish(String queue, String payload, String idempotencyKey) {
        String body = "{\"queue\":\"" + json(queue) + "\",\"payload\":" + payload + "}";
        return post("/v1/queue/publish", body, idempotencyKey);
    }

    public void deleteCron(String id) {
        request("DELETE", "/v1/cron/delete/" + id, "", "cleanup-cron-" + id);
    }

    public void deleteQueue(String queue) {
        request("DELETE", "/v1/queue/delete/" + queue, "", "cleanup-queue-" + queue);
    }

    public static String cronId(String response) {
        Matcher match = Pattern.compile("\"job_id\"\\s*:\\s*\"([^\"]+)\"").matcher(response);
        if (!match.find()) throw new IllegalStateException("cron.create response missing job_id: " + response);
        return match.group(1);
    }

    private String post(String path, String body, String idempotencyKey) {
        return request("POST", path, body, idempotencyKey);
    }

    private String request(String method, String path, String body, String idempotencyKey) {
        for (int attempt = 0; attempt < 4; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                        .timeout(Duration.ofSeconds(30))
                        .header("Authorization", "Bearer " + apiKey)
                        .header("Content-Type", "application/json")
                        .header("Idempotency-Key", idempotencyKey)
                        .method(method, HttpRequest.BodyPublishers.ofString(body))
                        .build();
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
                String envelope = response.body();
                if (response.statusCode() == 429 && attempt < 3) {
                    sleepBackoff(response, attempt);
                    continue;
                }
                if (!isOk(envelope)) {
                    throw new InfraiException(errorCode(envelope), response.statusCode());
                }
                if (response.statusCode() >= 500) {
                    throw new InfraiException("HTTP_" + response.statusCode(), response.statusCode());
                }
                return envelope;
            } catch (IOException | InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new InfraiException("TRANSPORT", 0);
            }
        }
        throw new InfraiException("RATE_LIMIT", 429);
    }

    private static boolean isOk(String envelope) {
        Matcher m = Pattern.compile("\\\"ok\\\"\\s*:\\s*(true|false)").matcher(envelope);
        return m.find() && "true".equals(m.group(1));
    }

    private static String errorCode(String envelope) {
        Matcher m = Pattern.compile("\\\"code\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").matcher(envelope);
        return m.find() ? m.group(1) : "REQUEST_REJECTED";
    }

    private static void sleepBackoff(HttpResponse<String> response, int attempt) throws InterruptedException {
        long retryAfter = response.headers().firstValue("Retry-After").map(Long::parseLong).orElse(0L);
        long millis = retryAfter > 0 ? retryAfter * 1000 : (long) Math.pow(2, attempt) * 250;
        Thread.sleep(millis);
    }

    private static String json(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static final class InfraiException extends RuntimeException {
        public InfraiException(String code, int status) { super(code + " (HTTP " + status + ")"); }
    }
}
