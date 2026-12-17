package com.interviewprep.expense;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.interviewprep.common.error.ApiException;
import com.interviewprep.common.error.NotFoundException;

@Service
public class ExpenseService {

    private final ExpenseRepository expenses;

    public ExpenseService(ExpenseRepository expenses) {
        this.expenses = expenses;
    }

    @Transactional
    public ExpenseResponse create(ExpenseRequest request) {
        Expense expense = new Expense(request.amount(), request.category(), request.date(), cleanNote(request.note()));
        return ExpenseResponse.from(expenses.save(expense));
    }

    /** Every filter is optional; {@code from} and {@code to} are both inclusive. Newest first. */
    @Transactional(readOnly = true)
    public List<ExpenseResponse> list(LocalDate from, LocalDate to, Category category) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Bad request",
                    "'from' (" + from + ") must not be after 'to' (" + to + ")");
        }
        Specification<Expense> spec = Specification.where(ExpenseSpecifications.onOrAfter(from))
                .and(ExpenseSpecifications.onOrBefore(to))
                .and(ExpenseSpecifications.inCategory(category));
        return expenses.findAll(spec, Sort.by(Sort.Order.desc("spentOn"), Sort.Order.desc("id")))
                .stream().map(ExpenseResponse::from).toList();
    }

    /**
     * The month is the half-open range [1st of the month, 1st of the next month): the first and the last
     * day are both inside, and there is no month-length or leap-year arithmetic to get wrong.
     */
    @Transactional(readOnly = true)
    public ExpenseSummaryResponse summary(YearMonth month) {
        BigDecimal zero = BigDecimal.ZERO.setScale(Expense.SCALE);
        Map<Category, BigDecimal> totals = new EnumMap<>(Category.class);
        for (Category category : Category.values()) {
            totals.put(category, zero);
        }
        for (CategoryTotal row : expenses.totalsByCategory(month.atDay(1), month.plusMonths(1).atDay(1))) {
            totals.put(row.category(), row.total().setScale(Expense.SCALE, RoundingMode.UNNECESSARY));
        }
        BigDecimal overall = totals.values().stream().reduce(zero, BigDecimal::add);
        return new ExpenseSummaryResponse(month, totals, overall);
    }

    @Transactional(readOnly = true)
    public ExpenseResponse get(Long id) {
        return ExpenseResponse.from(find(id));
    }

    /**
     * Full replace (PUT). Two concurrent edits: the last one to commit wins, which is what PUT means.
     * A DELETE that commits between our read and our UPDATE leaves 0 rows to update: Hibernate detects
     * that at commit and GlobalExceptionHandler answers 409.
     */
    @Transactional
    public ExpenseResponse update(Long id, ExpenseRequest request) {
        Expense expense = find(id);
        expense.update(request.amount(), request.category(), request.date(), cleanNote(request.note()));
        return ExpenseResponse.from(expense);
    }

    @Transactional
    public void delete(Long id) {
        if (expenses.deleteByIdReturningCount(id) == 0) {
            throw notFound(id);
        }
    }

    private Expense find(Long id) {
        return expenses.findById(id).orElseThrow(() -> notFound(id));
    }

    private static NotFoundException notFound(Long id) {
        return new NotFoundException("Expense " + id + " not found");
    }

    /** The note is optional: store a blank one as null so "no note" has a single representation. */
    private static String cleanNote(String note) {
        return note == null || note.isBlank() ? null : note.trim();
    }
}
