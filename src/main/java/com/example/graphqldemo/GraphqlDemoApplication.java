package com.example.graphqldemo;

import java.util.List;

import com.example.graphqldemo.entity.Book;
import com.example.graphqldemo.entity.Genre;
import com.example.graphqldemo.repository.BookRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class GraphqlDemoApplication {

	public static void main(String[] args) {
		SpringApplication.run(GraphqlDemoApplication.class, args);
	}

	@Bean
	CommandLineRunner seedBooks(BookRepository repository) {
		return args -> {
			if (repository.count() == 0) {
				repository.saveAll(List.of(
						new Book("Spring in Action", "Craig Walls", Genre.NON_FICTION),
						new Book("Effective Java", "Joshua Bloch", Genre.NON_FICTION),
						new Book("Clean Code", "Robert C. Martin", Genre.NON_FICTION),
						new Book("The Pragmatic Programmer", "Andrew Hunt", Genre.NON_FICTION),
						new Book("Refactoring", "Martin Fowler", Genre.NON_FICTION),
						new Book("Design Patterns", "Erich Gamma", Genre.NON_FICTION),
						new Book("Domain-Driven Design", "Eric Evans", Genre.NON_FICTION),
						new Book("Java Concurrency in Practice", "Brian Goetz", Genre.NON_FICTION),
						new Book("Head First Design Patterns", "Eric Freeman", Genre.NON_FICTION),
						new Book("Working Effectively with Legacy Code", "Michael Feathers", Genre.NON_FICTION)));
			}
		};
	}

}