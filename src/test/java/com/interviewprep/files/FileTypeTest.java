package com.interviewprep.files;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FileTypeTest {

    @Test
    void recognisesEachAllowedTypeByItsSignature() {
        assertThat(FileType.detect(TestFiles.JPEG)).contains(FileType.JPEG);
        assertThat(FileType.detect(TestFiles.PNG)).contains(FileType.PNG);
        assertThat(FileType.detect(TestFiles.PDF)).contains(FileType.PDF);
    }

    @Test
    void rejectsAWindowsExecutableWhateverItIsCalled() {
        assertThat(FileType.detect(TestFiles.EXE)).isEmpty();
    }

    @Test
    void rejectsContentShorterThanTheSignature() {
        assertThat(FileType.detect(new byte[] {(byte) 0x89, 'P', 'N'})).isEmpty();
        assertThat(FileType.detect(new byte[0])).isEmpty();
    }
}
