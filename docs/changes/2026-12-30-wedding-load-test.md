# 2026-12-30: Limits found by a wedding load test

| Field | Value |
|---|---|
| Date | 2026-12-30 |
| Author | Munashe Mudabura, with Claude (AI pair programmer) |
| Base commit | `9397020` |
| Scope | Backend rate limits and media processing; docs |
| Schema migration | None |
| Breaking API changes | None |
| Build status at hand-off | 67 unit tests and 19 integration tests pass. The integration tests ran on a local PostgreSQL 16, because the authoring sandbox has no Docker. Run `cd backend && mvn verify` before merging |

## Why this change exists

A load test played one wedding: 466 guests upload 8,000 photos in 10 minutes, everyone on the
venue's Wi-Fi. Two limits stopped it.

## Summary

| Id | Problem | Fix |
|---|---|---|
| W1 | Joins (30 a minute) and uploads (60 a minute) were limited per IP address. A venue's Wi-Fi puts every guest behind one address, so the whole wedding shared one guest's allowance | Uploads are limited per guest (60 a minute, by membership id) with a ceiling of 3,000 a minute per address. Joins are limited to 600 a minute per address |
| W2 | The processing poller handled 3 photos and then slept 5 seconds, even with thousands waiting | Each poll works until the queue is empty. On a deploy it finishes the current batch and leaves the rest for the next start |

## Results

Same computer, photo (12 megapixels, 2 MB) and script before and after. The load generator, API,
PostgreSQL and storage (MinIO) shared 2 CPU cores. The API used the JAVA_OPTS suggested in
`docker-compose.override.yml`, except for 160 MB of metaspace instead of 128 MB.

| Everyone on one Wi-Fi | Before | After |
|---|---|---|
| Guests who got in | 86 of 466 | 466 of 466 |
| Photos accepted | 604 of 8,000 | 7,997 of 8,000 |
| Refused by rate limits | 1,255 | 0 |
| Photos prepared a minute | 32 | about 230 |
| All 8,000 photos ready | about 4 hours 10 minutes, worked out from 32 a minute | 35.5 minutes after the first guest |
| 95% of join, upload link and confirm calls | under 40 ms | under 170 ms |
| Most memory the API used | 623 MB | 636 MB |

Three uploads were lost in the "after" run because the test script reused connections that the
server was closing. With that corrected, a second run accepted all 8,000 with no errors. It was
stopped after the uploads.

With every phone on its own connection, the old code also accepted all 466 guests and 8,000
photos, with 95% of calls under 40 ms, but still prepared only 32 photos a minute. Calls are
slower with the fix because the API now prepares photos while guests upload.

A second processing worker was tried and left out. On this machine it was slower while guests
uploaded (972 photos prepared after 340 seconds, against 1,211 with one worker), and it used more
memory (656 MB, against a container limit of 700 MB).

## Tests added

- `MediaServiceTest.guestsOnOneWifiEachGetTheirOwnUploadLimit` (W1)
- `MediaProcessingSchedulerTest.onePollEmptiesTheQueue` (W2)
- `MediaProcessingSchedulerTest.closingTheAppFinishesTheCurrentBatchAndClaimsNoMore` (W2)

Also checked by hand: stopping the API with 183 photos waiting took 2.4 seconds. After a restart
all 240 photos were processed, each one once.

## Compatibility

- No new environment variables. The limits are in `application.yml` under `eventshare.ratelimit`.
- The nightly jobs share the processing thread, so they wait until the queue is empty.

## Rollback

Revert this change set. There is no migration.

## Follow-ups not done here

- HEIC and WebP uploads are accepted, but the thumbnailer cannot read them.
- Thumbnails ignore the EXIF orientation of phone photos.
