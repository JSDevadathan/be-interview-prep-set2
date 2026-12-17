package com.interviewprep.library.validation;

import java.time.Clock;
import java.time.Year;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class NotInFutureValidator implements ConstraintValidator<NotInFuture, Integer> {

    private final Clock clock;

    public NotInFutureValidator() {
        this(Clock.systemDefaultZone());
    }

    NotInFutureValidator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean isValid(Integer year, ConstraintValidatorContext context) {
        return year == null || year <= Year.now(clock).getValue();
    }
}
