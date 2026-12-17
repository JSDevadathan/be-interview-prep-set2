package com.interviewprep.files;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService service;

    public FileController(FileService service) {
        this.service = service;
    }

    /** {@code curl -F file=@photo.png localhost:8080/api/files} */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<FileResponse> upload(@RequestPart("file") MultipartFile file) {
        FileResponse created = service.upload(file);
        return ResponseEntity.created(URI.create("/api/files/" + created.id())).body(created);
    }

    @GetMapping
    public List<FileResponse> list() {
        return service.list();
    }

    /** Metadata only; the bytes are at {@code /api/files/{id}/content}. */
    @GetMapping("/{id}")
    public FileResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    /**
     * Sent as an attachment with the original name. Spring quotes and escapes the value, so a name can't
     * inject extra header parameters. {@code nosniff} stops browsers guessing a different type than the
     * one we detected.
     */
    @GetMapping("/{id}/content")
    public ResponseEntity<InputStreamResource> download(@PathVariable Long id) {
        FileDownload file = service.download(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(file.originalName()))
                .header("X-Content-Type-Options", "nosniff")
                .body(new InputStreamResource(file.content()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * A plain {@code filename="..."} for ASCII names, which every client reads (curl -J ignores
     * {@code filename*}). Other names use {@code filename*=UTF-8''...} (RFC 5987), which browsers prefer;
     * Spring then also fills {@code filename} with an encoded fallback.
     */
    private static String contentDisposition(String name) {
        ContentDisposition.Builder builder = ContentDisposition.attachment();
        boolean ascii = StandardCharsets.US_ASCII.newEncoder().canEncode(name);
        return (ascii ? builder.filename(name) : builder.filename(name, StandardCharsets.UTF_8)).build().toString();
    }
}
