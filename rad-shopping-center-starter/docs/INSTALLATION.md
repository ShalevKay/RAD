# Get the project running

[Home](../README.md) | [Your tasks](ASSIGNMENT.md)

## 1. Set up

Install and start [Docker Desktop](https://docs.docker.com/desktop/) (or Docker Engine with Compose on Linux). You will also need Git and an IDE such as IntelliJ IDEA or VS Code.

If installation is blocked by permissions, virtualization, a restart, or network access, tell your interviewer.

## 2. Run

Open a terminal in the folder containing `pom.xml` and run:

```shell
docker compose up --build
```

Open **http://localhost:9150**. Docker supplies Java 25, Maven, and PostgreSQL; you do not need local Java or Maven for this command.

![RAD ETX-2i-100G, a product available in the catalog](../src/main/resources/static/images/etx-2i-100g.png)

The database and UI start immediately. **A missing API message and `404` for `/api/products` are expected** until you complete Stage 1.

After implementing Stage 1, keep the app running and open another terminal in the same project folder. See the [testing guide](TESTING.md#check-your-api) for Windows and macOS commands.

## Develop from your IDE

To run Java outside Docker, select **JDK 25** in your IDE and Maven runner. Install Maven 3.9+ or use the IDE's Maven integration.

Stop the Docker app if it is running, then start only the database:

```shell
docker compose stop app
docker compose up -d db
```

Open the folder as a Maven project and run `ShoppingCenterApplication` from the IDE or with `mvn spring-boot:run`. Both app options use port 9150, so run only one at a time.

## Stop or reset

`docker compose down` stops the services but keeps your database. Rebuild after code changes with `docker compose up --build`.

**Only if you want to delete all exercise data and reload the seed**, run `docker compose down -v`. This cannot be undone.

If startup fails, check `docker version`, `docker compose ps`, JDK 25, and ports 9150 and 5433. Ask the interviewer if you are stuck.

The web app has no login and is available on your network. Use synthetic data only; do not expose it to the public Internet.
