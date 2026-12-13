package edu.digest.config;

public record DigestConfig(String apiKey, String baseUrl, String digestTaskUrl, String cronExpression) {
    public static DigestConfig fromEnvironment() {
        String key = required("INFRAI_API_KEY");
        String task = System.getenv().getOrDefault("DIGEST_TASK_URL", "https://example.com/game-digest");
        String cron = System.getenv().getOrDefault("DIGEST_CRON", "0 9 * * 1");
        return new DigestConfig(key, "https://api.infrai.cc", task, cron);
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Set " + name + " before running the service");
        }
        return value;
    }
}
