package com.interviewprep.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
class ExpenseControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ExpenseRepository expenses;

    @BeforeEach
    void cleanDatabase() {
        expenses.deleteAll();
    }

    @Test
    void createsAndFetchesAnExpense() throws Exception {
        long id = create("12.5", "FOOD", "2026-03-10", "  Lunch  ");

        mvc.perform(get("/api/expenses/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(12.50))
                .andExpect(jsonPath("$.category").value("FOOD"))
                .andExpect(jsonPath("$.date").value("2026-03-10"))
                .andExpect(jsonPath("$.note").value("Lunch"));
    }

    @Test
    void noteIsOptional() throws Exception {
        long id = create("3.00", "OTHER", "2026-03-10", null);

        mvc.perform(get("/api/expenses/{id}", id)).andExpect(jsonPath("$.note").value(nullValue()));
    }

    @Test
    void rejectsZeroAndNegativeAmounts() throws Exception {
        post(json("0", "FOOD", "2026-03-10", null)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
        post(json("-5.00", "FOOD", "2026-03-10", null)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    void rejectsMoreThanTwoDecimalPlacesInsteadOfRounding() throws Exception {
        post(json("10.555", "FOOD", "2026-03-10", null))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    void countsDecimalsAsWrittenSoTrailingZerosBeyondTwoAreRejected() throws Exception {
        post(json("1.230", "FOOD", "2026-03-10", null)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    void storesWholeAmountsWithTwoDecimals() throws Exception {
        String body = post(json("7", "FOOD", "2026-03-10", null)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).contains("\"amount\":7.00");
    }

    @Test
    void rejectsMissingCategoryAndDate() throws Exception {
        post("{\"amount\": 5.00}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.category").exists())
                .andExpect(jsonPath("$.errors.date").exists());
    }

    @Test
    void rejectsUnknownCategory() throws Exception {
        post(json("5.00", "SHOPPING", "2026-03-10", null))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE));
    }

    @Test
    void updatesAnExpense() throws Exception {
        long id = create("5.00", "FOOD", "2026-03-10", "Coffee");

        mvc.perform(put("/api/expenses/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json("80.00", "TRAVEL", "2026-03-11", "Train")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(80.00))
                .andExpect(jsonPath("$.category").value("TRAVEL"))
                .andExpect(jsonPath("$.date").value("2026-03-11"))
                .andExpect(jsonPath("$.note").value("Train"));
    }

    @Test
    void deletesAnExpense() throws Exception {
        long id = create("5.00", "FOOD", "2026-03-10", null);

        mvc.perform(delete("/api/expenses/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/expenses/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void missingExpenseReturns404ForGetUpdateAndDelete() throws Exception {
        mvc.perform(get("/api/expenses/999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Expense 999 not found"));
        mvc.perform(put("/api/expenses/999").contentType(MediaType.APPLICATION_JSON)
                .content(json("5.00", "FOOD", "2026-03-10", null))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/expenses/999")).andExpect(status().isNotFound());
    }

    @Test
    void listsNewestFirst() throws Exception {
        create("1.00", "FOOD", "2026-03-01", "old");
        create("2.00", "FOOD", "2026-03-20", "new");

        mvc.perform(get("/api/expenses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].note", contains("new", "old")));
    }

    @Test
    void filtersByInclusiveDateRange() throws Exception {
        create("1.00", "FOOD", "2026-02-28", "before");
        create("2.00", "FOOD", "2026-03-01", "from");
        create("3.00", "FOOD", "2026-03-31", "to");
        create("4.00", "FOOD", "2026-04-01", "after");

        mvc.perform(get("/api/expenses").param("from", "2026-03-01").param("to", "2026-03-31"))
                .andExpect(jsonPath("$[*].note", contains("to", "from")));
    }

    @Test
    void filtersByCategoryAndDateTogether() throws Exception {
        create("1.00", "FOOD", "2026-03-05", "food-in-range");
        create("2.00", "BILLS", "2026-03-05", "bills-in-range");
        create("3.00", "FOOD", "2026-05-05", "food-out-of-range");

        mvc.perform(get("/api/expenses").param("category", "FOOD").param("from", "2026-03-01"))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/expenses").param("category", "FOOD")
                        .param("from", "2026-03-01").param("to", "2026-03-31"))
                .andExpect(jsonPath("$[*].note", contains("food-in-range")));
    }

    @Test
    void rejectsFromAfterTo() throws Exception {
        mvc.perform(get("/api/expenses").param("from", "2026-03-31").param("to", "2026-03-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("'from' (2026-03-31) must not be after 'to' (2026-03-01)"));
    }

    @Test
    void rejectsMalformedFilterValues() throws Exception {
        mvc.perform(get("/api/expenses").param("from", "31-03-2026")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/expenses").param("category", "SHOPPING")).andExpect(status().isBadRequest());
    }

    private long create(String amount, String category, String date, String note) throws Exception {
        String body = post(json(amount, category, date, note))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions post(String body) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** Amount is written as a raw JSON number, exactly as a client would send it. */
    static String json(String amount, String category, String date, String note) {
        return "{\"amount\": " + amount + ", \"category\": \"" + category + "\", \"date\": \"" + date + "\""
                + (note == null ? "" : ", \"note\": \"" + note + "\"") + "}";
    }
}
