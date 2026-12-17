package com.interviewprep.library.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class NotInFutureValidatorTest {

    private final NotInFutureValidator validator =
            new NotInFutureValidator(Clock.fixed(Instant.parse("2020-06-15T10:00:00Z"), ZoneOffset.UTC));

    @Test
    void acceptsCurrentAndPastYearsAndNull() {
        assertThat(validator.isValid(2020, null)).isTrue();
        assertThat(validator.isValid(1999, null)).isTrue();
        assertThat(validator.isValid(null, null)).isTrue();
    }

    @Test
    void rejectsNextYear() {
        assertThat(validator.isValid(2021, null)).isFalse();
    }
}
