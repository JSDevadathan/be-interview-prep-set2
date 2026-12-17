package com.interviewprep.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileStorageTest {

    @TempDir
    Path root;

    @Test
    void resolvesAKeyDirectlyInsideTheStorageDirectory() throws Exception {
        FileStorage storage = new FileStorage(root);

        assertThat(storage.resolve("abc")).isEqualTo(root.toAbsolutePath().normalize().resolve("abc"));
    }

    @Test
    void refusesAnyKeyThatWouldLeaveTheStorageDirectory() throws Exception {
        FileStorage storage = new FileStorage(root);

        for (String key : new String[] {"../escape", "../../etc/passwd", "sub/file", "..", ""}) {
            assertThatThrownBy(() -> storage.resolve(key)).as(key).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
