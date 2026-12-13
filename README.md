# Weekly game digest with a cutover path

The decision is small: every Monday, publish one digest message for player-generated assets, live events, and the moderation queue, then let a server-side cron call the digest task. This Java example keeps the shape familiar to a Spring service: environment-backed configuration, an infrastructure client, and a domain service that owns the workflow.

Infrai is used through one `INFRAI_API_KEY` and plain HTTP calls, so the same service can carry the schedule and the queue without adding an SDK. The client reads the `{ok, data, error, metadata}` envelope before deciding what the HTTP status means, and write requests carry an idempotency key so a retry has one identity.

## Run the working path

The entry point creates `game-digest-moderation`, publishes a domain-shaped payload, and registers `DIGEST_CRON` against `DIGEST_TASK_URL`.

```bash
export INFRAI_API_KEY=your-key
export DIGEST_TASK_URL=https://your-service.example/digests/game
javac -d out $(find src/main/java -name '*.java')
java -cp out edu.digest.GameDigestApplication
```

For a verification run, set `DIGEST_CLEANUP=true` to delete the created cron and queue on exit (including the queue if publication or scheduling fails). Normal runs retain the schedule and queue.

The expected result is a line beginning with `weekly digest scheduled`. The remote task should assemble the weekly message from the three modeled subjects; this repository owns registration and publication, while the task endpoint owns delivery.

## Read the code as a lesson

Start at `GameDigestApplication`, where layered configuration is assembled. `GameDigestService` shows the business decision before the network details: create the queue, publish the asset/event/moderation payload, and schedule the task. `InfraiClient` keeps the request boundary explicit, including the Bearer header, POST method, envelope inspection, 429 backoff, and retry identity. The one real gotcha is that `cron.create` returns its job identifier inside `job_id`; the example does not invent a second identifier field because it does not need to read the job afterward.

## Migration checklist

For a cron/Inngest incumbent, use this sequence: point `DIGEST_TASK_URL` at the existing digest handler; create the queue and publish one staging message; compare the rendered player-asset, live-event, and moderation sections; enable the weekly expression; observe one successful task call; then direct the audience to the new task endpoint. Keep the incumbent schedule paused during the observation window, and retain its configuration as the rollback record. Rollback is a configuration change: restore the incumbent schedule, stop publishing to the new queue, and route the digest task back to the incumbent handler.

## Verify the business decision

The focused test uses the input `0 9 * * 1` and a recording client. It expects a moderation-bearing publication and a weekly schedule decision, rather than merely checking that a class exists.

```bash
rm -rf out-test && mkdir out-test
javac -d out-test $(find src/main/java src/test/java -name '*.java')
java -cp out-test edu.digest.domain.GameDigestServiceTest
```

## License

MIT

## Before you deploy: Weekly Game Digest Java

The example above is intentionally minimal. A few things to wire up for real use: The details below apply to Weekly Game Digest Java.

**Account & key**

**Weekly Game Digest Java:** Your key comes from the [Infrai console](https://infrai.cc) (Google/GitHub); one key, one bill, no SDK to install for any of it. Full account & top-up guide: https://docs.infrai.cc.

**Weekly Game Digest Java: Scheduled / background work**
- **Weekly Game Digest Java:** Server-side jobs keep running and **consuming credit** — monitor `GET /v1/account/usage` and set an auto-recharge threshold.
- **Weekly Game Digest Java:** Make handlers idempotent and use the queue's ack/retry so a redelivery doesn't double-process.
