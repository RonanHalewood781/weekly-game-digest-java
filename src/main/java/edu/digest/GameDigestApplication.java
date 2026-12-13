package edu.digest;

import edu.digest.config.DigestConfig;
import edu.digest.domain.GameDigestService;
import edu.digest.infrai.InfraiClient;

public final class GameDigestApplication {
    public static void main(String[] args) {
        DigestConfig config = DigestConfig.fromEnvironment();
        GameDigestService service = new GameDigestService(
                new InfraiClient(config.baseUrl(), config.apiKey()),
                config.digestTaskUrl(), config.cronExpression());
        System.out.println(service.scheduleWeeklyDigest(Boolean.parseBoolean(System.getenv("DIGEST_CLEANUP"))));
    }
}
