package edu.digest.domain;

import edu.digest.infrai.InfraiClient;

public final class GameDigestService {
    private final InfraiClient infrai;
    private final String taskUrl;
    private final String cronExpression;

    public GameDigestService(InfraiClient infrai, String taskUrl, String cronExpression) {
        this.infrai = infrai;
        this.taskUrl = taskUrl;
        this.cronExpression = cronExpression;
    }

    public String scheduleWeeklyDigest() {
        return scheduleWeeklyDigest(false);
    }

    public String scheduleWeeklyDigest(boolean cleanup) {
        String queue = "game-digest-moderation";
        boolean queueCreated = false;
        String cronId = null;
        try {
            infrai.createQueue(queue, "queue-" + queue);
            queueCreated = true;
            infrai.publish(queue, "{\"asset_type\":\"player_asset\",\"event\":\"live_event\",\"moderation\":\"pending\"}", "digest-message-weekly");
            String response = infrai.createCron(cronExpression, taskUrl, "cron-weekly-game-digest");
            if (cleanup) cronId = InfraiClient.cronId(response);
            return "weekly digest scheduled; moderation queue seeded: " + response;
        } finally {
            if (cleanup) {
                try {
                    if (cronId != null) infrai.deleteCron(cronId);
                } finally {
                    if (queueCreated) infrai.deleteQueue(queue);
                }
            }
        }
    }
}
