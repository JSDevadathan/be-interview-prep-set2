package com.interviewprep.files;

import java.util.Arrays;

import org.springframework.mock.web.MockMultipartFile;

/** Minimal byte sequences that start with each format's real signature. */
final class TestFiles {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};
    static final byte[] PDF = "%PDF-1.7\n%test\n".getBytes();
    /** Every Windows executable starts with "MZ". */
    static final byte[] EXE = {'M', 'Z', (byte) 0x90, 0, 3, 0, 0, 0, 4, 0};

    private TestFiles() {
    }

    static MockMultipartFile part(String name, byte[] content) {
        // The client-supplied Content-Type is deliberately misleading: the service must ignore it.
        return new MockMultipartFile("file", name, "image/png", content);
    }

    /** A PNG padded to exactly {@code size} bytes. */
    static byte[] pngOfSize(int size) {
        return Arrays.copyOf(PNG, size);
    }
}
