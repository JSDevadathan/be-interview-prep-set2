package com.interviewprep.expense;

import java.math.BigDecimal;

/** One row of the monthly summary query: a category and the exact SUM of its amounts. */
public record CategoryTotal(Category category, BigDecimal total) {
}
