package com.interviewprep.expense;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {

    /** One statement: returns 0 if the expense doesn't exist, so the service can answer 404 without a pre-check. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Expense e where e.id = :id")
    int deleteByIdReturningCount(@Param("id") Long id);
}
