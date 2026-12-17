package com.interviewprep.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FileControllerTest.FixedClock.class)
class FileControllerTest {

    static final Instant NOW = Instant.parse("2026-03-10T09:15:00Z");
    static final int FIVE_MB = 5 * 1024 * 1024;

    /** A parent folder for the storage directory, so tests can check nothing was written beside it. */
    @TempDir
    static Path sandbox;

    @DynamicPropertySource
    static void storageDir(DynamicPropertyRegistry registry) {
        registry.add("app.files.storage-dir", () -> sandbox.resolve("store").toString());
    }

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    StoredFileRepository files;

    @BeforeEach
    void clean() throws IOException {
        files.deleteAll();
        try (Stream<Path> stored = Files.list(store())) {
            for (Path path : stored.toList()) {
                Files.delete(path);
            }
        }
    }

    @Test
    void storesTheRecordAndListsIt() throws Exception {
        upload(TestFiles.part("photo.png", TestFiles.PNG))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/files/")))
                .andExpect(jsonPath("$.originalName").value("photo.png"))
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andExpect(jsonPath("$.size").value(TestFiles.PNG.length))
                .andExpect(jsonPath("$.uploadedAt").value("2026-03-10T09:15:00Z"));

        mvc.perform(get("/api/files"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].originalName").value("photo.png"));
        assertThat(storedFiles()).hasSize(1);
    }

    @Test
    void acceptsJpegAndPdfAndRecordsTheDetectedType() throws Exception {
        long jpeg = id(upload(TestFiles.part("cat.JPG", TestFiles.JPEG)).andExpect(status().isCreated()));
        long pdf = id(upload(TestFiles.part("cv.pdf", TestFiles.PDF)).andExpect(status().isCreated()));

        // The client sent image/png for both; we store what the bytes actually are.
        mvc.perform(get("/api/files/{id}", jpeg)).andExpect(jsonPath("$.contentType").value("image/jpeg"));
        mvc.perform(get("/api/files/{id}", pdf)).andExpect(jsonPath("$.contentType").value("application/pdf"));
    }

    @Test
    void rejectsAnExecutableRenamedToLookLikeAnImage() throws Exception {
        upload(TestFiles.part("photo.png", TestFiles.EXE))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Unsupported file type"))
                .andExpect(jsonPath("$.detail").value(containsString("photo.png")));

        assertThat(files.count()).isZero();
        assertThat(storedFiles()).isEmpty();
    }

    @Test
    void rejectsOtherFileTypes() throws Exception {
        upload(TestFiles.part("notes.txt", "hello".getBytes())).andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void rejectsANameWhoseExtensionDisagreesWithTheContent() throws Exception {
        upload(TestFiles.part("report.pdf", TestFiles.PNG))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.detail").value(containsString("PNG")));
        upload(TestFiles.part("photo", TestFiles.PNG)).andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void acceptsAFileOfExactlyFiveMegabytes() throws Exception {
        upload(TestFiles.part("big.png", TestFiles.pngOfSize(FIVE_MB))).andExpect(status().isCreated());
    }

    @Test
    void rejectsAFileOverFiveMegabytes() throws Exception {
        upload(TestFiles.part("huge.png", TestFiles.pngOfSize(FIVE_MB + 1)))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.title").value("File too large"))
                .andExpect(jsonPath("$.detail").value("Files may be at most 5 MB"));

        assertThat(storedFiles()).isEmpty();
    }

    @Test
    void rejectsAnEmptyFileAndAMissingFilePart() throws Exception {
        upload(TestFiles.part("empty.png", new byte[0]))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Empty file"));
        mvc.perform(multipart("/api/files")).andExpect(status().isBadRequest());
    }

    @Test
    void pathTricksInTheNameNeverEscapeTheStorageDirectory() throws Exception {
        for (String name : List.of("../../evil.png", "..\\..\\evil.png", "/etc/evil.png", "C:\\temp\\evil.png")) {
            upload(TestFiles.part(name, TestFiles.PNG))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.originalName").value("evil.png"));
        }

        // Only the storage directory exists in the sandbox, and it holds just our UUID-named files.
        try (Stream<Path> sandboxEntries = Files.list(sandbox)) {
            assertThat(sandboxEntries.toList()).containsExactly(store());
        }
        assertThat(storedFiles()).hasSize(4)
                .allSatisfy(path -> assertThat(path.getFileName().toString()).matches("[0-9a-f-]{36}"));
    }

    @Test
    void rejectsANameThatIsOnlyAPath() throws Exception {
        upload(TestFiles.part("../", TestFiles.PNG)).andExpect(status().isBadRequest());
    }

    @Test
    void downloadsTheOriginalBytesUnderTheOriginalName() throws Exception {
        long id = id(upload(TestFiles.part("holiday photo.png", TestFiles.PNG)));

        mvc.perform(get("/api/files/{id}/content", id))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(TestFiles.PNG))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("filename=\"holiday photo.png\"")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void encodesANonAsciiNameForTheDownloadHeader() throws Exception {
        long id = id(upload(TestFiles.part("résumé.pdf", TestFiles.PDF)));

        mvc.perform(get("/api/files/{id}/content", id))
                .andExpect(header().string("Content-Disposition",
                        containsString("filename*=UTF-8''r%C3%A9sum%C3%A9.pdf")));
    }

    @Test
    void escapesQuotesSoANameCannotAddHeaderParameters() throws Exception {
        long id = id(upload(TestFiles.part("a\"; filename=\"evil.png", TestFiles.PNG)));

        mvc.perform(get("/api/files/{id}/content", id))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"a\\\"; filename=\\\"evil.png\""));
    }

    @Test
    void deleteRemovesBothTheFileAndItsRecord() throws Exception {
        long id = id(upload(TestFiles.part("photo.png", TestFiles.PNG)));
        assertThat(storedFiles()).hasSize(1);

        mvc.perform(delete("/api/files/{id}", id)).andExpect(status().isNoContent());

        assertThat(files.count()).isZero();
        assertThat(storedFiles()).isEmpty();
        mvc.perform(get("/api/files/{id}/content", id)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/files/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("File " + id + " not found"));
    }

    @Test
    void aRecordWhoseBytesAreMissingDownloadsAsNotFound() throws Exception {
        long id = id(upload(TestFiles.part("photo.png", TestFiles.PNG)));
        Files.delete(storedFiles().get(0));

        mvc.perform(get("/api/files/{id}/content", id)).andExpect(status().isNotFound());
    }

    @Test
    void unknownAndMalformedIds() throws Exception {
        mvc.perform(get("/api/files/999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/files/999/content")).andExpect(status().isNotFound());
        mvc.perform(get("/api/files/abc")).andExpect(status().isBadRequest());
    }

    private ResultActions upload(MockMultipartFile file) throws Exception {
        return mvc.perform(multipart("/api/files").file(file));
    }

    private static long id(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private static Path store() {
        return sandbox.resolve("store").toAbsolutePath().normalize();
    }

    private static List<Path> storedFiles() throws IOException {
        try (Stream<Path> stored = Files.list(store())) {
            return stored.toList();
        }
    }
}
