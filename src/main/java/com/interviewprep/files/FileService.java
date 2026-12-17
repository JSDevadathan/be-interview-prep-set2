package com.interviewprep.files;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import com.interviewprep.common.error.ApiException;
import com.interviewprep.common.error.NotFoundException;

@Service
public class FileService {

    private static final int MAX_NAME_LENGTH = 255;

    private final StoredFileRepository files;
    private final FileStorage storage;
    private final Clock clock;
    private final DataSize maxFileSize;

    public FileService(StoredFileRepository files, FileStorage storage, Clock clock, MultipartProperties multipart) {
        this.files = files;
        this.storage = storage;
        this.clock = clock;
        this.maxFileSize = multipart.getMaxFileSize();
    }

    /**
     * Checks size, then content, then that the name's extension agrees with the content. Writes the bytes
     * first and the record second: if saving the record fails we delete the bytes, so there is never a
     * record pointing at a missing file. Not @Transactional: the single save() has its own transaction,
     * and we don't want a database transaction held open while a 5 MB file is copied to disk.
     */
    public FileResponse upload(MultipartFile upload) {
        if (upload.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Empty file", "The uploaded file is empty");
        }
        // Tomcat enforces the same limit before we get here; this check covers anything that skips the
        // servlet container's multipart parsing (MockMvc tests, a different server).
        if (upload.getSize() > maxFileSize.toBytes()) {
            throw tooLarge(maxFileSize);
        }
        String name = cleanName(upload.getOriginalFilename());
        FileType type = detectType(upload, name);

        String key = UUID.randomUUID().toString();
        storage.write(key, open(upload));
        try {
            StoredFile saved = files.save(new StoredFile(key, name, type.mediaType(), upload.getSize(),
                    clock.instant()));
            return FileResponse.from(saved);
        } catch (RuntimeException e) {
            storage.delete(key);
            throw e;
        }
    }

    /** Newest first. */
    @Transactional(readOnly = true)
    public List<FileResponse> list() {
        return files.findAll(Sort.by(Sort.Order.desc("uploadedAt"), Sort.Order.desc("id")))
                .stream().map(FileResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public FileResponse get(Long id) {
        return FileResponse.from(find(id));
    }

    private StoredFile find(Long id) {
        return files.findById(id).orElseThrow(() -> notFound(id));
    }

    private static NotFoundException notFound(Long id) {
        return new NotFoundException("File " + id + " not found");
    }

    private static ApiException tooLarge(DataSize limit) {
        return new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "File too large",
                "Files may be at most " + limit.toMegabytes() + " MB");
    }

    private static FileType detectType(MultipartFile upload, String name) {
        byte[] header;
        try (InputStream in = upload.getInputStream()) {
            header = in.readNBytes(FileType.HEADER_LENGTH);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        FileType type = FileType.detect(header).orElseThrow(() -> unsupported(
                "'" + name + "' is not a JPEG, PNG or PDF file. Only those types are allowed"));
        String extension = StringUtils.getFilenameExtension(name);
        if (extension == null || !type.hasExtension(extension.toLowerCase(Locale.ROOT))) {
            throw unsupported("'" + name + "' contains " + type + " data, but its name does not end in a "
                    + type + " extension");
        }
        return type;
    }

    private static ApiException unsupported(String detail) {
        return new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported file type", detail);
    }

    /**
     * The name is only stored and echoed back, never used as a path, but we still keep just the last
     * segment (browsers like old IE send {@code C:\Users\me\photo.png}; an attacker can send
     * {@code ../../photo.png}), drop control characters that could break the download header, and cap
     * the length to fit the column.
     */
    static String cleanName(String original) {
        String name = original == null ? "" : original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").strip();
        if (name.isEmpty() || name.equals(".") || name.equals("..")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid file name", "The file needs a name");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid file name",
                    "File names may be at most " + MAX_NAME_LENGTH + " characters");
        }
        return name;
    }

    private static InputStream open(MultipartFile upload) {
        try {
            return upload.getInputStream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
