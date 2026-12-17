package com.interviewprep.library;

import java.time.Clock;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.interviewprep.common.error.ConflictException;
import com.interviewprep.common.error.NotFoundException;

@Service
public class BookService {

    private final BookRepository books;
    private final Clock clock;

    public BookService(BookRepository books, Clock clock) {
        this.books = books;
        this.clock = clock;
    }

    @Transactional
    public BookResponse create(BookRequest request) {
        String isbn = request.isbn().trim();
        if (books.existsByIsbn(isbn)) {
            throw duplicateIsbn(isbn);
        }
        Book book = new Book(request.title().trim(), request.author().trim(), isbn, request.publishedYear());
        // saveAndFlush so a unique-constraint race surfaces here (-> 409) and not at commit time.
        return BookResponse.from(books.saveAndFlush(book));
    }

    @Transactional(readOnly = true)
    public List<BookResponse> search(String title, String author) {
        Specification<Book> spec = Specification.where(BookSpecifications.titleContains(title))
                .and(BookSpecifications.authorContains(author));
        return books.findAll(spec, Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse get(Long id) {
        return BookResponse.from(find(id));
    }

    @Transactional
    public BookResponse update(Long id, BookRequest request) {
        Book book = find(id);
        String isbn = request.isbn().trim();
        if (books.existsByIsbnAndIdNot(isbn, id)) {
            throw duplicateIsbn(isbn);
        }
        book.update(request.title().trim(), request.author().trim(), isbn, request.publishedYear());
        return BookResponse.from(books.saveAndFlush(book));
    }

    @Transactional
    public void delete(Long id) {
        if (books.deleteIfAvailable(id) == 0) {
            find(id);
            throw new ConflictException("Book " + id + " is currently borrowed and cannot be deleted");
        }
    }

    @Transactional
    public BookResponse borrow(Long id, String memberId) {
        if (books.borrowIfAvailable(id, memberId.trim(), clock.instant()) == 0) {
            find(id); // 404 if the book does not exist...
            throw new ConflictException("Book " + id + " is already borrowed"); // ...otherwise it is taken
        }
        return get(id);
    }

    @Transactional
    public BookResponse returnBook(Long id) {
        if (books.returnIfBorrowed(id) == 0) {
            find(id);
            throw new ConflictException("Book " + id + " is not currently borrowed");
        }
        return get(id);
    }

    private Book find(Long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    private static ConflictException duplicateIsbn(String isbn) {
        return new ConflictException("A book with ISBN " + isbn + " already exists");
    }
}
