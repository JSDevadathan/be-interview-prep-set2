package com.interviewprep.expense;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * Money is a {@link BigDecimal} in a {@code DECIMAL(12,2)} column: base-10 and exact, so 0.10 + 0.20 is
 * exactly 0.30. A {@code double} would store 0.1 as 0.1000000000000000055... and totals would drift.
 */
@Entity
@Table(name = "expenses", indexes = @Index(name = "idx_expenses_spent_on", columnList = "spent_on"))
public class Expense {

    public static final int SCALE = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, precision = 12, scale = SCALE)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Category category;

    /** The day the money was spent. Named spentOn because DATE is a reserved word in SQL. */
    @Column(name = "spent_on", nullable = false)
    private LocalDate spentOn;

    @Column(length = 500)
    private String note;

    protected Expense() {
    }

    public Expense(BigDecimal amount, Category category, LocalDate spentOn, String note) {
        update(amount, category, spentOn, note);
    }

    public void update(BigDecimal amount, Category category, LocalDate spentOn, String note) {
        // Validation already allows at most 2 decimals; UNNECESSARY throws instead of silently rounding
        // if that guarantee is ever broken. setScale(2) also makes 5 and 5.0 both read back as 5.00.
        this.amount = amount.setScale(SCALE, RoundingMode.UNNECESSARY);
        this.category = category;
        this.spentOn = spentOn;
        this.note = note;
    }

    public Long getId() {
        return id;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Category getCategory() {
        return category;
    }

    public LocalDate getSpentOn() {
        return spentOn;
    }

    public String getNote() {
        return note;
    }
}
