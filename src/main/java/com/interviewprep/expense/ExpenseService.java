package com.interviewprep.expense;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional(readOnly = true)
    public List<ExpenseResponse> list() {
        return expenses.findAll(Sort.by(Sort.Order.desc("spentOn"), Sort.Order.desc("id")))
                .stream().map(ExpenseResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ExpenseResponse get(Long id) {
        return ExpenseResponse.from(find(id));
    }

    /** Full replace (PUT). Two concurrent edits: the last one to commit wins, which is what PUT means. */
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
