package com.interviewprep.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.YearMonth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ExpenseSummaryTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ExpenseService service;

    @Autowired
    ExpenseRepository expenses;

    @BeforeEach
    void cleanDatabase() {
        expenses.deleteAll();
    }

    @Test
    void includesTheFirstAndLastDayOfTheMonthAndNothingOutside() throws Exception {
        create("1000.00", "BILLS", "2026-01-31"); // day before: excluded
        create("10.00", "FOOD", "2026-02-01");    // first day: included
        create("20.00", "FOOD", "2026-02-28");    // last day: included
        create("2000.00", "BILLS", "2026-03-01"); // day after: excluded

        mvc.perform(get("/api/expenses/summary").param("month", "2026-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-02"))
                .andExpect(jsonPath("$.totals.FOOD").value(30.00))
                .andExpect(jsonPath("$.totals.BILLS").value(0.00))
                .andExpect(jsonPath("$.total").value(30.00));
    }

    @Test
    void includesTheLeapDay() throws Exception {
        create("5.00", "OTHER", "2028-02-29");
        create("7.00", "OTHER", "2028-03-01");

        assertThat(service.summary(YearMonth.of(2028, 2)).total()).isEqualByComparingTo("5.00");
    }

    @Test
    void totalsAreExact() throws Exception {
        create("0.10", "FOOD", "2026-02-10");
        create("0.20", "FOOD", "2026-02-11");

        ExpenseSummaryResponse summary = service.summary(YearMonth.of(2026, 2));

        // equals (not compareTo) also checks the scale: exactly 0.30, not 0.3 or 0.30000000000000004
        assertThat(summary.totals().get(Category.FOOD)).isEqualTo(new BigDecimal("0.30"));
        assertThat(summary.total()).isEqualTo(new BigDecimal("0.30"));
    }

    @Test
    void addsUpAcrossCategoriesAndListsEveryCategory() throws Exception {
        create("12.34", "FOOD", "2026-02-03");
        create("100.00", "TRAVEL", "2026-02-04");
        create("0.01", "TRAVEL", "2026-02-05");
        create("49.99", "BILLS", "2026-02-06");

        ExpenseSummaryResponse summary = service.summary(YearMonth.of(2026, 2));

        assertThat(summary.totals()).containsOnlyKeys(Category.values());
        assertThat(summary.totals().get(Category.FOOD)).isEqualTo(new BigDecimal("12.34"));
        assertThat(summary.totals().get(Category.TRAVEL)).isEqualTo(new BigDecimal("100.01"));
        assertThat(summary.totals().get(Category.BILLS)).isEqualTo(new BigDecimal("49.99"));
        assertThat(summary.totals().get(Category.OTHER)).isEqualTo(new BigDecimal("0.00"));
        assertThat(summary.total()).isEqualTo(new BigDecimal("162.34"));
    }

    @Test
    void emptyMonthHasZeroTotals() {
        ExpenseSummaryResponse summary = service.summary(YearMonth.of(2026, 6));

        assertThat(summary.totals().values()).allSatisfy(t -> assertThat(t).isEqualTo(new BigDecimal("0.00")));
        assertThat(summary.total()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void rejectsMissingOrMalformedMonth() throws Exception {
        mvc.perform(get("/api/expenses/summary")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/expenses/summary").param("month", "2026-13")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/expenses/summary").param("month", "February")).andExpect(status().isBadRequest());
    }

    private void create(String amount, String category, String date) throws Exception {
        mvc.perform(post("/api/expenses").contentType(MediaType.APPLICATION_JSON)
                        .content(ExpenseControllerTest.json(amount, category, date, null)))
                .andExpect(status().isCreated());
    }
}
