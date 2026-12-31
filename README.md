# my-running-tracker-api

Backend of [my-running-tracker](https://github.com/tmonegier/my-running-tracker). It is a Spring Boot app that GraalVM compiles to a native binary, so that it starts in a fraction of a second.

## Endpoints

Everything except `/api/hello` needs the header `Authorization: Bearer <key>`, where the key is the server's `API_KEY` variable. Without that variable the server refuses all of them.

| Request | What it does |
| --- | --- |
| `GET /api/hello` | Answers `{"message":"Hello, world!"}` |
| `GET /api/key` | Checks the key: 204 if it is right, 401 if not |
| `POST /api/runs` | Starts a run: `{"id":"<uuid, optional>","startedAt":"2026-12-31T07:00:00Z"}` |
| `POST /api/runs/{id}/points` | Adds a batch of 1 to 5000 points to an ongoing run |
| `GET /api/runs/{id}/points?fromSeq=0&limit=1000` | Reads points, also while the run is ongoing |
| `POST /api/runs/{id}/finish` | Ends the run and stores its summary and splits |
| `GET /api/runs?limit=50&offset=0` | History, newest first, without points |
| `GET /api/runs/{id}` | One run with its splits |
| `DELETE /api/runs/{id}` | Deletes a run with its points and splits |

A batch of points uses the same fields as the app:

```json
{ "fromSeq": 120, "points": [{ "lat": 48.85, "lng": 2.35, "t": 61000, "d": 172.4 }] }
```

`fromSeq` is the position of the first point of the batch, counted from 0. `t` is the active time in ms and `d` the total distance in metres. `brk` and `gap` are optional.

Requests can be sent again safely after a network failure. If a batch would leave a hole, the answer is 409 with the `pointCount` to resume from. Finishing also takes a `pointCount`, so a run cannot be finished with points missing:

```json
{ "pointCount": 121, "durationMs": 62000, "distanceM": 172.4, "bestKmMs": null, "hasGap": false,
  "splits": [{ "distanceM": 172.4, "durationMs": 62000 }] }
```

## Database

Postgres, hosted by Neon. [Liquibase](https://docs.liquibase.com) applies the files listed in `src/main/resources/db/changelog/db.changelog-master.yaml` when the app starts. To change the schema, add a new file in `changes/` and list it there. Never edit one that has already run, because Liquibase then refuses to start.

| Table | Content |
| --- | --- |
| `run` | One row per run: status, start, duration, distance, best kilometre |
| `track_point` | The GPS points of each run |
| `run_split` | The time of each kilometre of a finished run |

The connection comes from `PGHOST_UNPOOLED`, `PGDATABASE`, `PGUSER` and `PGPASSWORD`, which Vercel's Neon integration sets. Previews and production currently share the same database, so a schema change in a pull request reaches production data as soon as its preview starts.

## Run it

You need Java 25 and a Postgres database. The app listens on port 8080, or on `PORT` if it is set.

```bash
docker run -d --name runs-db -p 5432:5432 -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=running_tracker postgres:18
PGSSLMODE=disable API_KEY=dev ./mvnw spring-boot:run
curl -H 'Authorization: Bearer dev' localhost:8080/api/runs
```

Run the tests with `./mvnw test`. They start their own Postgres and need no Docker.

## Native binary

With Docker, nothing else is needed:

```bash
docker build -t running-tracker-api .
docker run --rm --network host -e PORT=8080 -e PGSSLMODE=disable -e API_KEY=dev running-tracker-api
```

Without Docker, use GraalVM 25 as your JDK (`JAVA_HOME`), on Linux:

```bash
./mvnw -Pnative -DskipTests native:compile
PGSSLMODE=disable API_KEY=dev ./target/api
```

The compilation takes a few minutes and about 5 GB of memory.

## Deployment

Vercel builds the `Dockerfile` and runs the image as a function ([container runtime](https://vercel.com/docs/functions/runtimes/container), in beta). It sends requests to port 80. `vercel.json` places it in Frankfurt, next to the database.
