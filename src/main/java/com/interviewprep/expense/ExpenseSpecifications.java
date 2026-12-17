package com.interviewprep.expense;

import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;

/** Optional list filters, combined with AND. A null argument means "no filter" (Specification ignores null). */
final class ExpenseSpecifications {

    private ExpenseSpecifications() {
    }

    /** Inclusive: an expense on {@code from} itself is included. */
    static Specification<Expense> onOrAfter(LocalDate from) {
        return from == null ? null : (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("spentOn"), from);
    }

    /** Inclusive: an expense on {@code to} itself is included. */
    static Specification<Expense> onOrBefore(LocalDate to) {
        return to == null ? null : (root, query, cb) -> cb.lessThanOrEqualTo(root.get("spentOn"), to);
    }

    static Specification<Expense> inCategory(Category category) {
        return category == null ? null : (root, query, cb) -> cb.equal(root.get("category"), category);
    }
}
