package com.interviewprep.library;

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

    public BookService(BookRepository books) {
        this.books = books;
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
        books.delete(find(id));
    }

    private Book find(Long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    private static ConflictException duplicateIsbn(String isbn) {
        return new ConflictException("A book with ISBN " + isbn + " already exists");
    }
}
