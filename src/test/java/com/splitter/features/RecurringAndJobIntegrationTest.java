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
class RecurringAndJobIntegrationTest {

    static final String JOB_TOKEN = "test-job-token-for-integration-tests-1234";

    @Autowired
    MockMvc mvc;
    TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(mvc);
    }

    private String rule(String start, Person... who) {
        StringBuilder ids = new StringBuilder();
        for (Person p : who) {
            if (ids.length() > 0) ids.append(',');
            ids.append(p.id());
        }
        return "{\"amountPaise\":120000,\"description\":\"Rent\",\"splitType\":\"EQUAL\",\"frequency\":\"MONTHLY\","
                + "\"startDate\":\"" + start + "\",\"participantUserIds\":[" + ids + "]}";
    }

    @Test
    void aRuleThatIsAlreadyDueCreatesItsFirstExpenseAtOnce() throws Exception {
        Person asha = api.signup("Asha", "rec-asha@example.com");
        Person ben = api.signup("Ben", "rec-ben@example.com");
        Long group = api.createGroup(asha, "Flat", ben);
        String yesterday = LocalDate.now(Dates.APP_ZONE).minusDays(1).toString();

        mvc.perform(post("/api/v1/groups/" + group + "/recurring").header("Authorization", asha.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(rule(yesterday, asha, ben)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true));

        mvc.perform(get("/api/v1/groups/" + group + "/expenses").header("Authorization", asha.bearer()))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].description").value("Rent"))
                .andExpect(jsonPath("$.items[0].amountPaise").value(120000));
    }

    @Test
    void aFutureRuleWaitsAndTheDailyJobNeverDuplicates() throws Exception {
        Person asha = api.signup("Asha", "rec2-asha@example.com");
        Long group = api.createGroup(asha, "Solo");
        String nextWeek = LocalDate.now(Dates.APP_ZONE).plusDays(7).toString();

        mvc.perform(post("/api/v1/groups/" + group + "/recurring").header("Authorization", asha.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(rule(nextWeek, asha)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/groups/" + group + "/expenses").header("Authorization", asha.bearer()))
                .andExpect(jsonPath("$.items", hasSize(0)));

        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/v1/internal/jobs/daily").header("X-Job-Token", JOB_TOKEN))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/api/v1/groups/" + group + "/expenses").header("Authorization", asha.bearer()))
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void aPastRuleCatchesUpOnceAndRerunningTheJobAddsNothing() throws Exception {
        Person asha = api.signup("Asha", "rec3-asha@example.com");
        Long group = api.createGroup(asha, "Solo");
        String threeMonthsAgo = LocalDate.now(Dates.APP_ZONE).minusMonths(3).toString();

        mvc.perform(post("/api/v1/groups/" + group + "/recurring").header("Authorization", asha.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(rule(threeMonthsAgo, asha)))
                .andExpect(status().isCreated());
        // Start date, +1, +2 and +3 months are all due by now.
        mvc.perform(get("/api/v1/groups/" + group + "/expenses").header("Authorization", asha.bearer()))
                .andExpect(jsonPath("$.items", hasSize(4)));

        mvc.perform(post("/api/v1/internal/jobs/daily").header("X-Job-Token", JOB_TOKEN)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/groups/" + group + "/expenses").header("Authorization", asha.bearer()))
                .andExpect(jsonPath("$.items", hasSize(4)));
    }

    @Test
    void onlyThePayerOrAnAdminCanStopARule() throws Exception {
        Person asha = api.signup("Asha", "rec4-asha@example.com");
        Person ben = api.signup("Ben", "rec4-ben@example.com");
        Long group = api.createGroup(asha, "Flat", ben);
        String nextWeek = LocalDate.now(Dates.APP_ZONE).plusDays(7).toString();
        String res = mvc.perform(post("/api/v1/groups/" + group + "/recurring").header("Authorization", ben.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(rule(nextWeek, asha, ben)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Integer ruleId = com.jayway.jsonpath.JsonPath.read(res, "$.id");

        Person eve = api.signup("Eve", "rec4-eve@example.com");
        mvc.perform(delete("/api/v1/recurring/" + ruleId).header("Authorization", eve.bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/recurring/" + ruleId).header("Authorization", ben.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/groups/" + group + "/recurring").header("Authorization", asha.bearer()))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void theJobEndpointNeedsTheRightToken() throws Exception {
        mvc.perform(post("/api/v1/internal/jobs/daily")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/internal/jobs/daily").header("X-Job-Token", "wrong-wrong-wrong-wrong-wrong"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/internal/jobs/daily").header("X-Job-Token", JOB_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recurringExpensesCreated").isNumber());
    }
}
