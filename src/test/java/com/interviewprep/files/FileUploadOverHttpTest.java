package com.interviewprep.files;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import com.jayway.jsonpath.JsonPath;

/**
 * Uploads over a real HTTP connection. MockMvc builds the multipart request in memory and skips Tomcat,
 * so only this test proves what real clients get: Tomcat enforcing {@code max-file-size} before any
 * controller runs, {@code GlobalExceptionHandler} turning that into a 413 ProblemDetail, and
 * {@code max-swallow-size} letting the client read the 413 instead of seeing the connection drop.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class FileUploadOverHttpTest {

    static final int FIVE_MB = 5 * 1024 * 1024;

    @TempDir
    static Path storageDir;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("app.files.storage-dir", storageDir::toString);
    }

    @Autowired
    TestRestTemplate http;

    @Autowired
    StoredFileRepository files;

    @BeforeEach
    void clean() {
        files.deleteAll();
    }

    @Test
    void tomcatRejectsAFileOverFiveMegabytesWithAProblemDetail() throws IOException {
        ResponseEntity<String> response = upload("huge.png", TestFiles.pngOfSize(FIVE_MB + 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat((String) JsonPath.read(response.getBody(), "$.title")).isEqualTo("File too large");
        assertThat((String) JsonPath.read(response.getBody(), "$.detail")).isEqualTo("Files may be at most 5 MB");
        assertThat(files.count()).isZero();
        try (Stream<Path> stored = Files.list(storageDir)) {
            assertThat(stored).isEmpty();
        }
    }

    /**
     * A file well past the limit, still within {@code server.tomcat.max-swallow-size} (10 MB). With
     * Tomcat's default of 2 MB, this test and the one above both fail: the connection is reset and the
     * client gets an I/O error instead of the 413 (checked with
     * {@code -DargLine="-Dserver.tomcat.max-swallow-size=2MB"}).
     */
    @Test
    void aFileFarOverTheLimitStillGetsA413RatherThanADroppedConnection() {
        ResponseEntity<String> response = upload("huge.png", TestFiles.pngOfSize(8 * 1024 * 1024));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat((String) JsonPath.read(response.getBody(), "$.title")).isEqualTo("File too large");
    }

    @Test
    void tomcatAcceptsAFileOfExactlyFiveMegabytes() {
        ResponseEntity<String> response = upload("big.png", TestFiles.pngOfSize(FIVE_MB));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat((Integer) JsonPath.read(response.getBody(), "$.size")).isEqualTo(FIVE_MB);
    }

    private ResponseEntity<String> upload(String name, byte[] content) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return name;
            }
        });
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        return http.postForEntity("/api/files", new HttpEntity<>(form, headers), String.class);
    }
}
