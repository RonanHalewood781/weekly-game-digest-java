package edu.digest.domain;

import edu.digest.infrai.InfraiClient;

public final class GameDigestServiceTest {
    public static void main(String[] args) {
        RecordingClient client = new RecordingClient();
        String result = new GameDigestService(client, "https://example.com/digest", "0 9 * * 1").scheduleWeeklyDigest();
        if (!client.publishedPayload.contains("moderation") || !client.cron.contains("0 9 * * 1")) {
            throw new AssertionError("the weekly decision must publish the moderation digest and schedule it");
        }
        if (!result.startsWith("weekly digest scheduled")) throw new AssertionError(result);
        RecordingClient cleanupClient = new RecordingClient();
        new GameDigestService(cleanupClient, "https://example.com/digest", "0 9 * * 1").scheduleWeeklyDigest(true);
        if (!cleanupClient.deletedCron || !cleanupClient.deletedQueue) throw new AssertionError("resources leaked");
        RecordingClient failedClient = new RecordingClient();
        failedClient.failPublish = true;
        try {
            new GameDigestService(failedClient, "https://example.com/digest", "0 9 * * 1").scheduleWeeklyDigest(true);
            throw new AssertionError("expected publication failure");
        } catch (IllegalStateException expected) {
            if (!failedClient.deletedQueue) throw new AssertionError("queue leaked after failure");
        }
        System.out.println("GameDigestServiceTest passed");
    }

    private static final class RecordingClient extends InfraiClient {
        private String publishedPayload = "";
        private String cron = "";
        private boolean deletedCron, deletedQueue, failPublish;
        @Override public void deleteCron(String id) {
            if (!id.equals("cron-test")) throw new AssertionError(id);
            deletedCron = true;
        }
        @Override public void deleteQueue(String queue) { deletedQueue = true; }
        RecordingClient() { super("https://api.infrai.cc", "test-key"); }
        @Override public String createQueue(String name, String key) { return "queue-created"; }
        @Override public String publish(String queue, String payload, String key) { if (failPublish) throw new IllegalStateException("publish failed"); publishedPayload = payload; return "published"; }
        @Override public String createCron(String expression, String task, String key) { cron = expression; return "{\"ok\":true,\"data\":{\"job_id\":\"cron-test\"}}"; }
    }
}
