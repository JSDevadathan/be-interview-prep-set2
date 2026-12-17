package com.interviewprep.files;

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

import com.interviewprep.common.error.NotFoundException;

@SpringBootTest
class FileDeleteConcurrencyTest {

    @Autowired
    FileService service;

    @Autowired
    StoredFileRepository files;

    @Test
    void onlyOneOfManySimultaneousDeletesSucceeds() throws Exception {
        files.deleteAll();
        Long id = service.upload(TestFiles.part("photo.png", TestFiles.PNG)).id();
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                try {
                    service.delete(id);
                    return true;
                } catch (NotFoundException e) {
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
        assertThat(files.existsById(id)).isFalse();
    }
}
