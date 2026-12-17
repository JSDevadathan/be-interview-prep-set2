package com.interviewprep.files;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/**
 * The allowed file types, recognised by their first bytes ("magic numbers") rather than by the file
 * name or the client's Content-Type header, which the client controls. {@code virus.exe} renamed to
 * {@code photo.png} still starts with {@code MZ}, so it matches nothing and is rejected.
 */
public enum FileType {

    JPEG("image/jpeg", Set.of("jpg", "jpeg"), 0xFF, 0xD8, 0xFF),
    PNG("image/png", Set.of("png"), 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A),
    PDF("application/pdf", Set.of("pdf"), '%', 'P', 'D', 'F', '-');

    /** The longest signature: how many bytes we need to read to recognise any allowed type. */
    public static final int HEADER_LENGTH = Arrays.stream(values()).mapToInt(t -> t.magic.length).max().orElseThrow();

    private final String mediaType;
    private final Set<String> extensions;
    private final byte[] magic;

    FileType(String mediaType, Set<String> extensions, int... magic) {
        this.mediaType = mediaType;
        this.extensions = extensions;
        this.magic = new byte[magic.length];
        for (int i = 0; i < magic.length; i++) {
            this.magic[i] = (byte) magic[i];
        }
    }

    public String mediaType() {
        return mediaType;
    }

    /** Whether a lower-case file extension (without the dot) belongs to this type. */
    public boolean hasExtension(String extension) {
        return extensions.contains(extension);
    }

    /** The type whose signature the given leading bytes start with, if any. */
    public static Optional<FileType> detect(byte[] header) {
        return Arrays.stream(values()).filter(type -> type.matches(header)).findFirst();
    }

    private boolean matches(byte[] header) {
        return header.length >= magic.length
                && Arrays.equals(header, 0, magic.length, magic, 0, magic.length);
    }
}
