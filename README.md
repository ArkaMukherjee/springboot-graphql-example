# graphql-demo

A Spring Boot 4.1 GraphQL demo (Java 17, Maven). It exposes a single GraphQL API for a `Book`
type, persisted in **PostgreSQL** via Spring Data JPA. Queries, mutations, and a WebSocket
subscription are all supported, and GraphiQL is enabled for interactive exploration.

## Tech stack

- Spring Boot 4.1 · Spring for GraphQL · Spring Data JPA (Hibernate)
- PostgreSQL 17 (via Docker Compose) — H2 in-memory for tests
- Java 17 · Maven (wrapper included)

## Prerequisites

- JDK 17+
- Docker (for the PostgreSQL container)

## Getting started

Use the Maven wrapper (`mvnw.cmd` on Windows, `./mvnw` elsewhere).

1. **Start PostgreSQL:**

   ```bash
   docker compose up -d
   ```

   This starts a `postgres:17` container with database `graphql_demo` and user/password
   `demo`/`demo` on port `5432`.

2. **Run the app:**

   ```bash
   mvnw.cmd spring-boot:run
   ```

   On first startup the `books` table is created automatically and seeded with 10 sample books
   (only when the table is empty).

3. **Explore the API:**

   - GraphQL endpoint: `http://localhost:8080/graphql`
   - GraphiQL UI: `http://localhost:8080/graphiql`

## GraphQL API

```graphql
type Query {
    greeting(name: String): String!
    books: [Book!]!
    bookById(id: ID!): Book
}

type Mutation {
    addBook(input: AddBookInput!): Book!
    deleteBook(id: ID!): Boolean!
}

type Subscription {
    bookAdded: Book!
}
```

### Example query

```graphql
{
  books {
    id
    title
    author
  }
}
```

### Example mutation

```graphql
mutation {
  addBook(input: { title: "The Mythical Man-Month", author: "Fred Brooks" }) {
    id
    title
    author
  }
}
```

Adding a book also emits it to any active `bookAdded` subscribers over WebSocket.

## Configuration

Datasource settings live in `src/main/resources/application.properties` and can be overridden with
environment variables:

| Variable                     | Default                                          |
| ---------------------------- | ------------------------------------------------ |
| `SPRING_DATASOURCE_URL`      | `jdbc:postgresql://localhost:5432/graphql_demo`  |
| `SPRING_DATASOURCE_USERNAME` | `demo`                                           |
| `SPRING_DATASOURCE_PASSWORD` | `demo`                                           |

Hibernate manages the schema for this demo (`spring.jpa.hibernate.ddl-auto=update`). For
production, use a migration tool (e.g. Flyway/Liquibase) instead.

### Timezone note (Windows/India)

pgjdbc sends the JVM's default timezone in the connection startup packet. On a Windows/India
machine that is the legacy `Asia/Calcutta`, which PostgreSQL rejects with
`FATAL: invalid value for parameter "TimeZone": "Asia/Calcutta"`. This project sets a valid JVM
timezone via `-Duser.timezone=UTC` in the `spring-boot-maven-plugin` configuration in `pom.xml`,
so `mvnw spring-boot:run` works out of the box. When running a packaged jar directly, pass the flag
yourself:

```bash
java -Duser.timezone=UTC -jar target/graphql-demo-0.0.1-SNAPSHOT.jar
```

## Build & test

```bash
mvnw.cmd package        # build (runs tests)
mvnw.cmd test           # run all tests
```

Tests run against an in-memory H2 database (configured in
`src/test/resources/application.properties`), so no live PostgreSQL is required.

## Project layout

```
src/main/java/com/example/graphqldemo/
  GraphqlDemoApplication.java   # entry point + seedBooks CommandLineRunner
  BookController.java           # @QueryMapping / @MutationMapping / @SubscriptionMapping
  Book.java                     # JPA @Entity (books table)
  BookRepository.java           # @GraphQlRepository extends JpaRepository
  AddBookInput.java             # input record for addBook
src/main/resources/
  application.properties        # PostgreSQL datasource + JPA config
  graphql/schema.graphqls       # GraphQL schema (SDL)
src/test/resources/
  application.properties        # H2 override for tests
docker-compose.yml              # PostgreSQL 17
```
