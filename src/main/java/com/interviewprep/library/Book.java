package com.interviewprep.library;

import java.time.Instant;

import org.hibernate.annotations.DynamicUpdate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * {@code @DynamicUpdate}: Hibernate's UPDATE writes only the columns that changed. Without it an edit
 * (PUT) rewrites every column from the copy it loaded, including {@code borrowed_by}, and would erase
 * a borrow or return that committed in between. Borrow state is changed only by the conditional
 * queries in {@link BookRepository}.
 */
@Entity
@DynamicUpdate
@Table(name = "books", uniqueConstraints = @UniqueConstraint(name = "uk_books_isbn", columnNames = "isbn"))
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false, length = 20)
    private String isbn;

    @Column(name = "published_year")
    private Integer publishedYear;

    /** Member currently holding the book; {@code null} means the book is available. */
    @Column(name = "borrowed_by")
    private String borrowedBy;

    @Column(name = "borrowed_at")
    private Instant borrowedAt;

    protected Book() {
    }

    public Book(String title, String author, String isbn, Integer publishedYear) {
        update(title, author, isbn, publishedYear);
    }

    public void update(String title, String author, String isbn, Integer publishedYear) {
        this.title = title;
        this.author = author;
        this.isbn = isbn;
        this.publishedYear = publishedYear;
    }

    public boolean isAvailable() {
        return borrowedBy == null;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthor() {
        return author;
    }

    public String getIsbn() {
        return isbn;
    }

    public Integer getPublishedYear() {
        return publishedYear;
    }

    public String getBorrowedBy() {
        return borrowedBy;
    }

    public Instant getBorrowedAt() {
        return borrowedAt;
    }
}
