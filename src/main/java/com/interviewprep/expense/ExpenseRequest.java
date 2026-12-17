package com.interviewprep.expense;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Jackson reads a JSON number straight into {@link BigDecimal} from its text, so {@code 0.1} arrives as
 * exactly 0.1 (it never passes through a double). {@code @Digits} rejects a third decimal place instead
 * of rounding it away. It counts the decimals as written, so even 1.230 is rejected: send 1.23.
 */
public record ExpenseRequest(
        @NotNull
        @Positive
        @Digits(integer = 10, fraction = 2, message = "must have at most 10 digits before and 2 after the decimal point")
        BigDecimal amount,
        @NotNull Category category,
        @NotNull LocalDate date,
        @Size(max = 500) String note) {
}
