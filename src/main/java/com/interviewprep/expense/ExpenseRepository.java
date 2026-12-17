package com.interviewprep.expense;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {

    /**
     * Totals per category for {@code from <= spentOn < toExclusive}, summed by the database in DECIMAL
     * arithmetic (exact). Categories with no expenses are simply absent from the result.
     */
    @Query("""
            select new com.interviewprep.expense.CategoryTotal(e.category, sum(e.amount))
            from Expense e
            where e.spentOn >= :from and e.spentOn < :toExclusive
            group by e.category
            """)
    List<CategoryTotal> totalsByCategory(@Param("from") LocalDate from, @Param("toExclusive") LocalDate toExclusive);

    /** One statement: returns 0 if the expense doesn't exist, so the service can answer 404 without a pre-check. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Expense e where e.id = :id")
    int deleteByIdReturningCount(@Param("id") Long id);
}
