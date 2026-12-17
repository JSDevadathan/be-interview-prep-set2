package com.interviewprep.library;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Year;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
class BookControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @BeforeEach
    void cleanDatabase() {
        books.deleteAll();
    }

    @Test
    void createsAndFetchesABook() throws Exception {
        long id = createBook("Clean Code", "Robert Martin", "9780132350884", 2008);

        mvc.perform(get("/api/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Clean Code"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void borrowingAnAlreadyBorrowedBookReturns409() throws Exception {
        long id = createBook("Refactoring", "Martin Fowler", "9780134757599", 2018);
        borrow(id, "member-1").andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.borrowedBy").value("member-1"));

        borrow(id, "member-2")
                .andExpect(status().isConflict())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.detail").value("Book " + id + " is already borrowed"));
    }

    @Test
    void returnedBookCanBeBorrowedAgain() throws Exception {
        long id = createBook("DDD", "Eric Evans", "9780321125217", 2003);
        borrow(id, "member-1").andExpect(status().isOk());

        mvc.perform(post("/api/books/{id}/return", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        borrow(id, "member-2").andExpect(status().isOk());
    }

    @Test
    void returningABookThatIsNotBorrowedReturns409() throws Exception {
        long id = createBook("DDD", "Eric Evans", "9780321125217", 2003);

        mvc.perform(post("/api/books/{id}/return", id)).andExpect(status().isConflict());
    }

    @Test
    void borrowingAMissingBookReturns404() throws Exception {
        borrow(999_999L, "member-1")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void borrowedBookCannotBeDeletedButReturnedOneCan() throws Exception {
        long id = createBook("Effective Java", "Joshua Bloch", "9780134685991", 2017);
        borrow(id, "member-1");

        mvc.perform(delete("/api/books/{id}", id)).andExpect(status().isConflict());

        mvc.perform(post("/api/books/{id}/return", id));
        mvc.perform(delete("/api/books/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/books/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsDuplicateIsbn() throws Exception {
        createBook("Book A", "Author A", "111", 2000);

        postBook("Book B", "Author B", "111", 2001)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A book with ISBN 111 already exists"));
    }

    @Test
    void rejectsMissingFieldsAndFuturePublishedYear() throws Exception {
        int nextYear = Year.now().getValue() + 1;

        postBook("", "", "", nextYear)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.author").exists())
                .andExpect(jsonPath("$.errors.isbn").exists())
                .andExpect(jsonPath("$.errors.publishedYear").value("must not be in the future"));
    }

    @Test
    void malformedJsonUsesTheSameErrorFormat() throws Exception {
        mvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void searchesByTitleOrAuthorIgnoringCase() throws Exception {
        createBook("Clean Code", "Robert Martin", "1", 2008);
        createBook("Clean Architecture", "Robert Martin", "2", 2017);
        createBook("Refactoring", "Martin Fowler", "3", 2018);

        mvc.perform(get("/api/books").param("title", "clean")).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/books").param("author", "fowler")).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/books").param("title", "clean").param("author", "MARTIN"))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/books")).andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void updatesABook() throws Exception {
        long id = createBook("Old", "Author", "42", 2000);

        mvc.perform(put("/api/books/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("New", "Author", "42", 2001)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New"))
                .andExpect(jsonPath("$.publishedYear").value(2001));
    }

    @Test
    void updatingToAnotherBooksIsbnReturns409() throws Exception {
        createBook("Book A", "Author A", "111", 2000);
        long b = createBook("Book B", "Author B", "222", 2001);

        mvc.perform(put("/api/books/{id}", b).contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("Book B", "Author B", "111", 2001)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A book with ISBN 111 already exists"));
    }

    @Test
    void missingBookReturns404ForUpdateDeleteAndReturn() throws Exception {
        long missing = 999_999L;

        mvc.perform(put("/api/books/{id}", missing).contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("T", "A", "1", 2000)))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/books/{id}", missing)).andExpect(status().isNotFound());
        mvc.perform(post("/api/books/{id}/return", missing)).andExpect(status().isNotFound());
    }

    @Test
    void borrowingWithBlankMemberIdReturns400() throws Exception {
        long id = createBook("DDD", "Eric Evans", "9780321125217", 2003);

        borrow(id, " ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.memberId").exists());
        mvc.perform(get("/api/books/{id}", id)).andExpect(jsonPath("$.available").value(true));
    }

    private long createBook(String title, String author, String isbn, int year) throws Exception {
        String body = postBook(title, author, isbn, year)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions postBook(String title, String author, String isbn, int year) throws Exception {
        return mvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON)
                .content(bookJson(title, author, isbn, year)));
    }

    private ResultActions borrow(long id, String memberId) throws Exception {
        return mvc.perform(post("/api/books/{id}/borrow", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":\"" + memberId + "\"}"));
    }

    private static String bookJson(String title, String author, String isbn, int year) {
        return """
                {"title":"%s","author":"%s","isbn":"%s","publishedYear":%d}
                """.formatted(title, author, isbn, year);
    }
}
