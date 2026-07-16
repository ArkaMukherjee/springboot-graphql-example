package com.example.graphqldemo.controller;

import java.util.List;

import com.example.graphqldemo.entity.Book;
import com.example.graphqldemo.model.AddBookInput;
import com.example.graphqldemo.repository.BookRepository;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SubscriptionMapping;
import org.springframework.stereotype.Controller;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Controller
public class BookController {

    private final BookRepository repository;

    // Multicast sink: every active subscriber receives books added after they subscribe.
    private final Sinks.Many<Book> bookAddedSink = Sinks.many().multicast().onBackpressureBuffer();

    public BookController(BookRepository repository) {
        this.repository = repository;
    }

    @QueryMapping
    public String greeting(@Argument String name) {
        return "Hello, " + (name != null ? name : "world") + "!";
    }

    // The `books` and `bookById` query fields are intentionally NOT handled here — they are
    // auto-served by BookRepository via @GraphQlRepository, so this boilerplate is unnecessary.
    //
    // No extra interface is needed: JpaRepository<Book, Long> already extends
    // QueryByExampleExecutor<Book>, which is exactly what @GraphQlRepository auto-registration
    // hooks into. Matching is by GraphQL OUTPUT TYPE (not field name), for fields under `Query`
    // that have no explicit @QueryMapping DataFetcher:
    //   - a field returning [Book] (e.g. `books`)   -> findAll()
    //   - a field returning Book   (e.g. `bookById`) -> lookup by the `id` argument (Query-by-Example)
    //
    // Note: auto-fetching covers QUERY fields only. Mutations (addBook, deleteBook) and the
    // subscription (bookAdded) below still require explicit @MutationMapping/@SubscriptionMapping.
//    @QueryMapping
//    public List<Book> books() {
//        return repository.findAll();
//    }
//
//    @QueryMapping
//    public Book bookById(@Argument Long id) {
//        return repository.findById(id).orElse(null);
//    }

    @MutationMapping
    public Book addBook(@Argument AddBookInput input) {
        Book saved = repository.save(new Book(input.title(), input.author()));
        bookAddedSink.tryEmitNext(saved);
        return saved;
    }

    @MutationMapping
    public boolean deleteBook(@Argument Long id) {
        if (!repository.existsById(id)) {
            return false;
        }
        repository.deleteById(id);
        return true;
    }

    @SubscriptionMapping
    public Flux<Book> bookAdded() {
        return bookAddedSink.asFlux();
    }
}
