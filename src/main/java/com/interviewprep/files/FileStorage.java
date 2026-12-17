package com.interviewprep.files;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Reads and writes file bytes inside one storage directory. Files are named by a server-generated UUID,
 * so a user-supplied name like {@code ../../etc/passwd} can never reach a path. {@link #resolve} still
 * checks every path stays directly inside the directory, as a second guard.
 */
@Component
public class FileStorage {

    private final Path root;

    public FileStorage(@Value("${app.files.storage-dir}") Path storageDir) throws IOException {
        this.root = storageDir.toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    /** Fails if the key already exists: keys are fresh UUIDs, so a clash means something is badly wrong. */
    public void write(String key, InputStream content) {
        try (content) {
            Files.copy(content, resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store file " + key, e);
        }
    }

    /** Opens the file for reading; throws {@link java.nio.file.NoSuchFileException} if it is missing. */
    public InputStream read(String key) throws IOException {
        return Files.newInputStream(resolve(key));
    }

    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not delete file " + key, e);
        }
    }

    Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!root.equals(path.getParent())) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return path;
    }
}
