# my-running-tracker-api

Backend of [my-running-tracker](https://github.com/tmonegier/my-running-tracker). It is a Spring Boot app that GraalVM compiles to a native binary, so that it starts in a fraction of a second.

## Endpoint

| Request | Response |
| --- | --- |
| `GET /api/hello` | `{"message":"Hello, world!"}` |

## Run it

You need Java 25. The app listens on port 8080, or on `PORT` if it is set.

```bash
./mvnw spring-boot:run
curl localhost:8080/api/hello
```

Run the tests with `./mvnw test`.

## Native binary

With Docker, nothing else is needed:

```bash
docker build -t running-tracker-api .
docker run --rm -p 8080:80 running-tracker-api
```

Without Docker, use GraalVM 25 as your JDK (`JAVA_HOME`), on Linux:

```bash
./mvnw -Pnative -DskipTests native:compile
./target/api
```

The compilation takes a few minutes and about 5 GB of memory.

## Deployment

Vercel builds the `Dockerfile` and runs the image as a function ([container runtime](https://vercel.com/docs/functions/runtimes/container), in beta). It sends requests to port 80.
