package com.example.graphqldemo.entity;

/**
 * Book genre. Constant names must match the {@code Genre} enum values in
 * {@code src/main/resources/graphql/schema.graphqls} so Spring for GraphQL maps them by name.
 */
public enum Genre {
    FICTION,
    NON_FICTION,
    SCIENCE_FICTION,
    FANTASY,
    MYSTERY,
    BIOGRAPHY
}
