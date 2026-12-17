package com.interviewprep.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.interviewprep.common.error.ConflictException;

@SpringBootTest
class BookBorrowConcurrencyTest {

    @Autowired
    BookService service;

    @Autowired
    BookRepository books;

    @Test
    void onlyOneOfManySimultaneousBorrowsSucceeds() throws Exception {
        books.deleteAll();
        Long id = service.create(new BookRequest("SICP", "Abelson", "9780262510875", 1996)).id();
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            String member = "member-" + i;
            results.add(pool.submit(() -> {
                start.await();
                try {
                    service.borrow(id, member);
                    return true;
                } catch (ConflictException e) {
                    return false;
                }
            }));
        }
        start.countDown();

        int successes = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                successes++;
            }
        }
        pool.shutdown();

        assertThat(successes).isEqualTo(1);
        assertThat(service.get(id).available()).isFalse();
    }
}
