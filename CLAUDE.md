# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

Spring Boot 4.1 GraphQL demo (Java 17, Maven). Serves a single GraphQL API for a `Book` type,
persisted in **PostgreSQL** via Spring Data JPA. A `docker-compose.yml` provisions the local
Postgres instance; tests run against an in-memory H2 database instead.

## Commands

Use the Maven wrapper (`mvnw.cmd` on Windows, `./mvnw` elsewhere).

- Start Postgres: `docker compose up -d` (database `graphql_demo`, user/password `demo`/`demo`)
- Run the app: `mvnw.cmd spring-boot:run` — GraphQL endpoint at `http://localhost:8080/graphql`
- Build: `mvnw.cmd package`
- Run all tests: `mvnw.cmd test`
- Run a single test: `mvnw.cmd test -Dtest=GraphqlDemoApplicationTests#contextLoads`

GraphiQL is enabled (`spring.graphql.graphiql.enabled=true`). Explore the schema interactively
at `http://localhost:8080/graphiql` while the app is running.

## Architecture

Spring for GraphQL wires the schema to controller methods and repositories by convention — there
is no manual resolver registration.

- `src/main/resources/graphql/schema.graphqls` — the GraphQL schema (SDL). Spring auto-loads any
  `*.graphqls` under `resources/graphql/`. **Schema and controller must stay in sync**: each field
  under `type Query`/`type Mutation`/`type Subscription` maps to a matching `@QueryMapping`,
  `@MutationMapping`, or `@SubscriptionMapping` method whose name matches the field.
- `BookController` — a `@Controller` (not `@RestController`). Backs the `greeting`, `books`, and
  `bookById` queries; the `addBook`/`deleteBook` mutations; and the `bookAdded` subscription.
  `@Argument` binds GraphQL arguments to method parameters by name. `addBook` emits to a
  `Sinks.Many` multicast sink that feeds the subscription.
- `Book` — a JPA `@Entity` mapped to the `books` table, with a generated identity `id`. Its
  getters (`getId()`, `getTitle()`, `getAuthor()`) resolve the `Book` type's fields.
- `BookRepository` — a `@GraphQlRepository` extending `JpaRepository<Book, Long>`.
- `AddBookInput` — a record binding the `AddBookInput` SDL input type.
- `GraphqlDemoApplication` — hosts a `CommandLineRunner` (`seedBooks`) that inserts sample books
  on startup **only when the `books` table is empty**.

Adding a query/mutation means editing both the schema and adding a matching mapping method. New
types generally map to records (inputs) or entities (persisted types) whose accessors match the
SDL field names.

## Persistence & configuration

- `src/main/resources/application.properties` — PostgreSQL datasource (override via
  `SPRING_DATASOURCE_*` env vars), `spring.jpa.hibernate.ddl-auto=update` so Hibernate manages the
  schema for this demo (use migrations in production), and `PostgreSQLDialect`.
- **Timezone gotcha**: pgjdbc sends the JVM's default timezone in the connection startup packet.
  On Windows/India that is the legacy `Asia/Calcutta`, which Postgres rejects with
  `FATAL: invalid value for parameter "TimeZone"`. The fix is a valid JVM timezone —
  `-Duser.timezone=UTC` is set via the `spring-boot-maven-plugin` `<jvmArguments>` in `pom.xml`.
  (JDBC-URL params like `connectTimeZone` and container `TZ`/`PGTZ` do **not** fix it, because they
  don't change what the driver puts in the startup packet.)

## Testing

Tests use `spring-boot-starter-graphql-test`. `src/test/resources/application.properties` overrides
the datasource to in-memory H2 (with `H2Dialect` and `ddl-auto=create-drop`), so tests run without
a live Postgres. Prefer `GraphQlTester` for querying the GraphQL API in integration tests; the
existing test only verifies the Spring context loads.
