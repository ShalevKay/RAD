# Testing made simple

[Home](../README.md) | [Your tasks](ASSIGNMENT.md) | [API examples](API.md)

Run commands from the extracted project's root folder, the folder containing `pom.xml`, `compose.yaml`, and `check-api.ps1`. Docker Desktop must be running. Docker supplies Python for API checks; installing Python locally is not required. The first check may need to download the Python container image.

## Start with the supplied test

With JDK 25 and Maven:

```shell
mvn clean test
```

Or run it as part of the Docker build: `docker compose build app`. The test checks startup, seed data, the supplied order entities, and images using H2. It does **not** test your API or PostgreSQL concurrency.

## Check your API

Start the app from your IDE as described in the [installation guide](INSTALLATION.md), and keep it running. The commands below target that local app on **http://localhost:9150**. Run each check after implementing its stage.

On macOS, the checker runs in a Docker container. Its own `localhost` is the container, not your Mac, so the commands use `host.docker.internal:9150` to reach the app on your Mac's localhost. On Windows, the PowerShell script makes the same translation automatically.

If the app itself runs in Docker Compose instead, add `-Docker` to the Windows commands. For macOS, remove `--base-url http://host.docker.internal:9150` to target the Compose `app` service. In both cases the app must already be running; the checker does not start it. The macOS Docker Compose commands without `--base-url` also work on Linux when the app runs in Compose.

Stages 2-4 **create orders and consume stock**. They do not reset data. Check the [stock prerequisites](#results-and-exercise-data) before running them.

### Stage 1: Catalog

Windows:
```powershell
.\check-api.ps1 -Stage 1
```

macOS:
```shell
docker compose --profile checks run --rm --no-deps checks --base-url http://host.docker.internal:9150 catalog
```

### Stage 2: Orders

Windows:
```powershell
.\check-api.ps1 -Stage 2 -AllowWrites
```

macOS:
```shell
docker compose --profile checks run --rm --no-deps checks --base-url http://host.docker.internal:9150 orders --allow-writes
```

### Stage 3: Concurrent orders

Windows:
```powershell
.\check-api.ps1 -Stage 3 -AllowWrites
```

macOS:
```shell
docker compose --profile checks run --rm --no-deps checks --base-url http://host.docker.internal:9150 concurrency --allow-writes
```

Use PostgreSQL to verify concurrency, not only an in-memory database.

### Stage 4: Safe retries

Windows:
```powershell
.\check-api.ps1 -Stage 4 -AllowWrites
```

macOS:
```shell
docker compose --profile checks run --rm --no-deps checks --base-url http://host.docker.internal:9150 idempotency --allow-writes
```

### Stage 5: Load

Repeat with 1, 10, and 20 workers under similar conditions, and compare the results.

Windows:
```powershell
.\check-api.ps1 -Stage 5 -Requests 100 -Workers 1
.\check-api.ps1 -Stage 5 -Requests 100 -Workers 10
.\check-api.ps1 -Stage 5 -Requests 100 -Workers 20
```

macOS:
```shell
docker compose --profile checks run --rm --no-deps checks --base-url http://host.docker.internal:9150 load --requests 100 --workers 1
docker compose --profile checks run --rm --no-deps checks --base-url http://host.docker.internal:9150 load --requests 100 --workers 10
docker compose --profile checks run --rm --no-deps checks --base-url http://host.docker.internal:9150 load --requests 100 --workers 20
```

Compare throughput, client-observed p95 latency, and errors. This is not a production benchmark.

### Results and exercise data

The catalog check fails with `404` on the untouched starter, as expected. Each scenario is printed as `[PASS]`, `[FAIL]`, or `[NOT TESTED]`, followed by a summary. Each check stops at its first failure; remaining scenarios are reported as not tested. Failures and connection problems use a nonzero exit code.

On Windows, the script prints the target, script's project folder, and selected check. The project folder shown does not prove which app is running at that address.

| Write check | Stock needed |
| --- | --- |
| Stage 2: orders | At least 4 units of `ETX-2i-100G` |
| Stage 3: concurrency | Exactly 5 units of `ETX-2i-400G`; sends 20 orders |
| Stage 4: retries | At least 2 units of `MiNID` |

Use exercise data only. To rerun write checks, restore test fixtures or deliberately [reset the exercise database](INSTALLATION.md#stop-or-reset), which deletes its data.

The check implementations are grouped by stage in `tools/api_checks/`. `tools/check_api.py` registers each stage's suites and prints their combined results. Previous Windows commands using names such as `.\check-api.ps1 catalog` still work. With Python 3.11+ installed locally, `python tools/check_api.py catalog` is another option.

## Add your own tests

Cover filters and unknown products, invalid input, successful orders, rollback, and concurrency against PostgreSQL. For retries, check replay, simultaneous requests, conflicting payloads, and a new key. The supplied checker does not verify database order/item rows.
