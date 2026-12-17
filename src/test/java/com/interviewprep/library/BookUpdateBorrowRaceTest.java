package com.interviewprep.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Reproduces the "PUT races a borrow" interleaving deterministically: the edit loads the book,
 * a borrow commits in another transaction, then the edit is flushed. The borrow must survive.
 */
@SpringBootTest
class BookUpdateBorrowRaceTest {

    @Autowired
    BookService service;

    @Autowired
    BookRepository books;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Test
    void editingABookDoesNotEraseABorrowThatCommittedInBetween() {
        books.deleteAll();
        Long id = service.create(new BookRequest("Old title", "Author", "race-1", 2000)).id();

        transactionTemplate.executeWithoutResult(status -> {
            Book loadedBeforeBorrow = books.findById(id).orElseThrow();

            // Another request borrows the book and commits while this edit is in progress.
            CompletableFuture.runAsync(() -> service.borrow(id, "alice")).join();

            loadedBeforeBorrow.update("New title", "Author", "race-1", 2000);
            books.flush();
        });

        BookResponse book = service.get(id);
        assertThat(book.title()).isEqualTo("New title");
        assertThat(book.borrowedBy()).isEqualTo("alice");
        assertThat(book.available()).isFalse();
    }
}
