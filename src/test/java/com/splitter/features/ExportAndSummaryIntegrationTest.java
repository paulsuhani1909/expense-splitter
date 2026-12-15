package com.splitter.features;

import com.splitter.TestApi;
import com.splitter.TestApi.Person;
import com.splitter.common.Dates;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExportAndSummaryIntegrationTest {

    @Autowired
    MockMvc mvc;
    TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(mvc);
    }

    @Test
    void expensesCsvListsEveryExpenseAndDefusesFormulas() throws Exception {
        Person asha = api.signup("Asha", "csv-asha@example.com");
        Person ben = api.signup("Ben", "csv-ben@example.com");
        Long group = api.createGroup(asha, "Flat 4B", ben);
        api.createExpense(group, asha, 17400, "Groceries, fruit", "2026-12-01", asha, ben);
        api.createExpense(group, ben, 5000, "=HYPERLINK(1)", "2026-12-02", asha, ben);

        String csv = mvc.perform(get("/api/v1/groups/" + group + "/export/expenses.csv")
                        .header("Authorization", asha.bearer()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("flat-4b-expenses.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertTrue(csv.contains("Date,Description,Paid by,Amount (INR)"), csv);
        assertTrue(csv.contains("\"Groceries, fruit\""), csv);
        assertTrue(csv.contains("174.00"), csv);
        assertTrue(csv.contains("'=HYPERLINK(1)"), csv);
        assertTrue(!csv.contains(",=HYPERLINK(1)"), csv);
    }

    @Test
    void settlementsCsvHasAHeaderEvenWhenEmpty() throws Exception {
        Person asha = api.signup("Asha", "csv2-asha@example.com");
        Long group = api.createGroup(asha, "Solo");
        mvc.perform(get("/api/v1/groups/" + group + "/export/settlements.csv").header("Authorization", asha.bearer()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Recorded at,Status,From,To")));
    }

    @Test
    void nonMembersCannotExportOrSummarise() throws Exception {
        Person asha = api.signup("Asha", "csv3-asha@example.com");
        Person eve = api.signup("Eve", "csv3-eve@example.com");
        Long group = api.createGroup(asha, "Private");
        mvc.perform(get("/api/v1/groups/" + group + "/export/expenses.csv").header("Authorization", eve.bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/groups/" + group + "/summary").header("Authorization", eve.bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/groups/" + group + "/export/expenses.csv"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void summaryTotalsCategoriesAndComparesWithThePreviousMonth() throws Exception {
        Person asha = api.signup("Asha", "sum-asha@example.com");
        Person ben = api.signup("Ben", "sum-ben@example.com");
        Long group = api.createGroup(asha, "Flat", ben);
        api.createExpense(group, asha, 30000, "Swiggy dinner", "2026-11-05", asha, ben);
        api.createExpense(group, ben, 10000, "Eggs and bread", "2026-11-09", asha, ben);
        api.createExpense(group, ben, 5000, "Misc", "2026-10-20", asha, ben);

        mvc.perform(get("/api/v1/groups/" + group + "/summary?month=2026-11").header("Authorization", asha.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-11"))
                .andExpect(jsonPath("$.totalPaise").value(40000))
                .andExpect(jsonPath("$.expenseCount").value(2))
                .andExpect(jsonPath("$.previousMonthTotalPaise").value(5000))
                .andExpect(jsonPath("$.members", hasSize(2)))
                .andExpect(jsonPath("$.categories[0].category").value("FOOD"))
                .andExpect(jsonPath("$.categories[0].totalPaise").value(30000))
                .andExpect(jsonPath("$.topExpenses[0].description").value("Swiggy dinner"));
    }

    @Test
    void anEmptyMonthIsZeroesNotAnError() throws Exception {
        Person asha = api.signup("Asha", "sum2-asha@example.com");
        Long group = api.createGroup(asha, "Empty");
        mvc.perform(get("/api/v1/groups/" + group + "/summary?month=2020-01").header("Authorization", asha.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPaise").value(0))
                .andExpect(jsonPath("$.categories", hasSize(0)));
    }

    @Test
    void aBadMonthIsRejected() throws Exception {
        Person asha = api.signup("Asha", "sum3-asha@example.com");
        Long group = api.createGroup(asha, "Bad");
        mvc.perform(get("/api/v1/groups/" + group + "/summary?month=nope").header("Authorization", asha.bearer()))
                .andExpect(status().isBadRequest());
    }
}
