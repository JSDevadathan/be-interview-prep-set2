package com.interviewprep.expense;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;

/** {@code totals} always holds every category (0.00 when nothing was spent), so its shape never changes. */
public record ExpenseSummaryResponse(YearMonth month, Map<Category, BigDecimal> totals, BigDecimal total) {
}
