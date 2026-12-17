package com.interviewprep.files;

import java.time.Instant;

public record FileResponse(Long id, String originalName, String contentType, long size, Instant uploadedAt) {

    static FileResponse from(StoredFile file) {
        return new FileResponse(file.getId(), file.getOriginalName(), file.getContentType(), file.getSize(),
                file.getUploadedAt());
    }
}
