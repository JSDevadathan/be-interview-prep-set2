package com.interviewprep.expense;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Forces the PUT-vs-DELETE race deterministically, without threads or sleeps: right after the PUT has
 * loaded the expense, a separate transaction deletes the row and commits. The PUT's UPDATE then hits
 * 0 rows at commit, which must come back as 409, not 500.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ExpenseUpdateDeleteRaceTest {

    @Autowired
    MockMvc mvc;

    @MockitoSpyBean
    ExpenseRepository expenses;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PlatformTransactionManager transactionManager;

    /** Bound to the PUT's transaction, so the loaded entity is the one Hibernate flushes at commit. */
    @PersistenceContext
    EntityManager entityManager;

    @Test
    void updateOfAnExpenseDeletedMidRequestReturns409() throws Exception {
        String body = mvc.perform(post("/api/expenses").contentType(MediaType.APPLICATION_JSON)
                        .content(ExpenseControllerTest.json("5.00", "FOOD", "2026-03-10", null)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        TransactionTemplate otherRequest = new TransactionTemplate(transactionManager);
        otherRequest.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        doAnswer(invocation -> {
            // The repository is a proxy of an interface, so load the row ourselves instead of callRealMethod().
            Optional<Expense> loaded = Optional.ofNullable(entityManager.find(Expense.class, invocation.getArgument(0)));
            // A concurrent DELETE commits after our read, before our UPDATE.
            otherRequest.executeWithoutResult(tx -> jdbc.update("delete from expenses where id = ?", id));
            return loaded;
        }).when(expenses).findById(anyLong());

        mvc.perform(put("/api/expenses/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(ExpenseControllerTest.json("9.00", "TRAVEL", "2026-03-11", null)))
                .andExpect(status().isConflict())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail")
                        .value("The resource was changed or deleted by another request; reload it and try again"));
    }
}
