package com.example.graphqldemo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.example.graphqldemo.controller.BookController;
import com.example.graphqldemo.entity.Book;
import com.example.graphqldemo.entity.Genre;
import com.example.graphqldemo.repository.BookRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.tester.AutoConfigureGraphQlTester;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.transaction.annotation.Transactional;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/**
 * Integration tests for {@link BookController}, driving the GraphQL API end-to-end with
 * {@link GraphQlTester} against the in-memory H2 database (see
 * {@code src/test/resources/application.properties}).
 *
 * <p>The class is {@code @Transactional}: each test runs in a transaction that is rolled back
 * afterwards, so mutations do not leak between tests. The {@code seedBooks} runner commits its
 * sample data once at startup, so every test starts from that committed baseline.
 */
@SpringBootTest
@AutoConfigureGraphQlTester
@Transactional
class BookControllerTest {

    /** Projection for binding {@code Book} results without touching the JPA entity. */
    record BookView(String id, String title, String author) {
    }

    @Autowired
    GraphQlTester graphQlTester;

    @Autowired
    BookRepository repository;

    // ---------------------------------------------------------------- greeting

    @Test
    void greetingReturnsDefaultWhenNoNameGiven() {
        graphQlTester.document("{ greeting }")
                .execute()
                .path("greeting").entity(String.class).isEqualTo("Hello, world!");
    }

    @Test
    void greetingUsesProvidedName() {
        graphQlTester.document("query($name: String){ greeting(name: $name) }")
                .variable("name", "Ada")
                .execute()
                .path("greeting").entity(String.class).isEqualTo("Hello, Ada!");
    }

    // ------------------------------------------------------------------- books

    @Test
    void booksReturnsAllPersistedBooks() {
        int expected = (int) repository.count();

        List<BookView> books = graphQlTester.document("{ books { id title author } }")
                .execute()
                .path("books").entityList(BookView.class).get();

        assertThat(books).hasSize(expected);
        assertThat(books).extracting(BookView::title).contains("Effective Java");
    }

    // ---------------------------------------------------------------- bookById

    @Test
    void bookByIdReturnsMatchingBook() {
        Book existing = repository.findAll().get(0);

        graphQlTester.document("query($id: ID!){ bookById(id: $id){ id title author } }")
                .variable("id", existing.getId())
                .execute()
                .path("bookById.title").entity(String.class).isEqualTo(existing.getTitle())
                .path("bookById.author").entity(String.class).isEqualTo(existing.getAuthor());
    }

    @Test
    void bookByIdReturnsNullForUnknownId() {
        graphQlTester.document("query($id: ID!){ bookById(id: $id){ id } }")
                .variable("id", 999_999)
                .execute()
                .path("bookById").valueIsNull();
    }

    /** Projection including the genre enum. */
    record BookGenreView(String title, Genre genre) {
    }

    @Test
    void bookGenreIsExposedAsGraphQlEnum() {
        repository.save(new Book("Dune", "Frank Herbert", Genre.SCIENCE_FICTION));

        List<BookGenreView> books = graphQlTester.document("{ books { title genre } }")
                .execute()
                .path("books").entityList(BookGenreView.class).get();

        assertThat(books).anySatisfy(b -> {
            assertThat(b.title()).isEqualTo("Dune");
            assertThat(b.genre()).isEqualTo(Genre.SCIENCE_FICTION);
        });
    }

    // ---------------------------------------------------------------- addBook

    @Test
    void addBookPersistsAndReturnsCreatedBook() {
        long before = repository.count();

        String id = graphQlTester.document(
                        "mutation($input: AddBookInput!){ addBook(input: $input){ id title author } }")
                .variable("input", Map.of("title", "Refactoring", "author", "Martin Fowler"))
                .execute()
                .path("addBook.title").entity(String.class).isEqualTo("Refactoring")
                .path("addBook.author").entity(String.class).isEqualTo("Martin Fowler")
                .path("addBook.id").entity(String.class).get();

        assertThat(repository.count()).isEqualTo(before + 1);
        assertThat(repository.findById(Long.valueOf(id)))
                .isPresent()
                .get()
                .satisfies(b -> assertThat(b.getTitle()).isEqualTo("Refactoring"));
    }

    // -------------------------------------------------------------- deleteBook

    @Test
    void deleteBookReturnsTrueAndRemovesExistingBook() {
        Book saved = repository.save(new Book("Throwaway", "Nobody"));

        graphQlTester.document("mutation($id: ID!){ deleteBook(id: $id) }")
                .variable("id", saved.getId())
                .execute()
                .path("deleteBook").entity(Boolean.class).isEqualTo(true);

        assertThat(repository.existsById(saved.getId())).isFalse();
    }

    @Test
    void deleteBookReturnsFalseForUnknownId() {
        graphQlTester.document("mutation($id: ID!){ deleteBook(id: $id) }")
                .variable("id", 999_999)
                .execute()
                .path("deleteBook").entity(Boolean.class).isEqualTo(false);
    }

    // ------------------------------------------------------------- bookAdded

    @Test
    void bookAddedEmitsBooksCreatedAfterSubscription() {
        // The multicast sink buffers emissions made before the first subscriber, so other tests'
        // additions may be replayed here. Use a unique title and filter to it so this test is
        // independent of execution order.
        String uniqueTitle = "Streamed-" + java.util.UUID.randomUUID();

        Flux<String> titles = graphQlTester.document("subscription { bookAdded { title } }")
                .executeSubscription()
                .toFlux("bookAdded.title", String.class)
                .filter(uniqueTitle::equals);

        StepVerifier.create(titles)
                .then(() -> graphQlTester.document(
                                "mutation($input: AddBookInput!){ addBook(input: $input){ id } }")
                        .variable("input", Map.of("title", uniqueTitle, "author", "Author"))
                        .execute())
                .expectNext(uniqueTitle)
                .thenCancel()
                .verify(Duration.ofSeconds(5));
    }
}
