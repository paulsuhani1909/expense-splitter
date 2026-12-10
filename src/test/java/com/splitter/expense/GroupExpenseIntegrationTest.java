package com.splitter.expense;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises the whole week-2 flow against a real (in-memory) database: signup two users, form a group,
 * add an expense, and check the balances it produces -- the same path a real roommate group would take.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GroupExpenseIntegrationTest {

    @Autowired
    MockMvc mvc;

    private String signupAndGetToken(String name, String email) throws Exception {
        String body = """
                {"name":"%s","email":"%s","password":"password123"}""".formatted(name, email);
        String res = mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.accessToken");
    }

    private Long signupAndGetId(String name, String email) throws Exception {
        String body = """
                {"name":"%s","email":"%s","password":"password123"}""".formatted(name, email);
        String res = mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(res, "$.user.id");
        return id.longValue();
    }

    @Test
    void fullRoommateFlow_createGroup_addExpense_checkBalances() throws Exception {
        String ashaToken = signupAndGetToken("Asha", "asha-flow@example.com");
        String benToken = signupAndGetToken("Ben", "ben-flow@example.com");

        String groupRes = mvc.perform(post("/api/v1/groups").header("Authorization", "Bearer " + ashaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Flat 4B"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.members", org.hamcrest.Matchers.hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        Long groupId = ((Integer) JsonPath.read(groupRes, "$.id")).longValue();

        mvc.perform(post("/api/v1/groups/" + groupId + "/members").header("Authorization", "Bearer " + ashaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ben-flow@example.com"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members", org.hamcrest.Matchers.hasSize(2)));

        Long ashaId = ((Integer) JsonPath.read(groupRes, "$.members[0].userId")).longValue();
        // Ben's id: fetch the group again and find the non-Asha member.
        String groupAfterAdd = mvc.perform(get("/api/v1/groups/" + groupId)
                        .header("Authorization", "Bearer " + ashaToken))
                .andReturn().getResponse().getContentAsString();
        java.util.List<Integer> ids = JsonPath.read(groupAfterAdd, "$.members[*].userId");
        Long benId = ids.stream().map(Integer::longValue).filter(id -> !id.equals(ashaId)).findFirst().orElseThrow();

        // Asha pays 1000 paise, split equally between Asha and Ben: 500 / 500.
        String expenseBody = """
                {"amountPaise":1000,"description":"Groceries","splitType":"EQUAL",
                 "expenseDate":"2026-12-01","participantUserIds":[%d,%d]}""".formatted(ashaId, benId);
        mvc.perform(post("/api/v1/groups/" + groupId + "/expenses").header("Authorization", "Bearer " + ashaToken)
                        .contentType(MediaType.APPLICATION_JSON).content(expenseBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.splits", org.hamcrest.Matchers.hasSize(2)));

        mvc.perform(get("/api/v1/groups/" + groupId + "/balances").header("Authorization", "Bearer " + ashaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.userId == " + ashaId + ")].netBalancePaise").value(500))
                .andExpect(jsonPath("$[?(@.userId == " + benId + ")].netBalancePaise").value(-500));

        // Ben cannot be removed while he still owes money.
        mvc.perform(delete("/api/v1/groups/" + groupId + "/members/" + benId)
                        .header("Authorization", "Bearer " + ashaToken))
                .andExpect(status().isBadRequest());

        // Ben is a member, not an admin, and did not pay, so he cannot delete Asha's expense.
        String listRes = mvc.perform(get("/api/v1/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + ashaToken))
                .andReturn().getResponse().getContentAsString();
        Long expenseId = ((Integer) JsonPath.read(listRes, "$.items[0].id")).longValue();

        mvc.perform(delete("/api/v1/expenses/" + expenseId).header("Authorization", "Bearer " + benToken))
                .andExpect(status().isForbidden());

        // Asha (the payer) can delete it.
        mvc.perform(delete("/api/v1/expenses/" + expenseId).header("Authorization", "Bearer " + ashaToken))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/groups/" + groupId + "/balances").header("Authorization", "Bearer " + ashaToken))
                .andExpect(jsonPath("$[?(@.userId == " + ashaId + ")].netBalancePaise").value(0));
    }

    @Test
    void nonMemberCannotPostExpenseOrSeeGroup() throws Exception {
        String ownerToken = signupAndGetToken("Cara", "cara-flow@example.com");
        signupAndGetToken("Outsider", "outsider-flow@example.com");
        String outsiderToken = signupAndGetToken("Outsider2", "outsider2-flow@example.com");

        String groupRes = mvc.perform(post("/api/v1/groups").header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Private trip"}"""))
                .andReturn().getResponse().getContentAsString();
        Long groupId = ((Integer) JsonPath.read(groupRes, "$.id")).longValue();

        mvc.perform(get("/api/v1/groups/" + groupId).header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + outsiderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountPaise":100,"description":"x","splitType":"EQUAL",
                                 "expenseDate":"2026-12-01","participantUserIds":[1]}"""))
                .andExpect(status().isForbidden());
    }

    @Test
    void sameIdempotencyKeyDoesNotCreateTwoExpenses() throws Exception {
        String token = signupAndGetToken("Dev", "dev-flow@example.com");
        String groupRes = mvc.perform(post("/api/v1/groups").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Solo group"}"""))
                .andReturn().getResponse().getContentAsString();
        Long groupId = ((Integer) JsonPath.read(groupRes, "$.id")).longValue();
        Long userId = ((Integer) JsonPath.read(groupRes, "$.members[0].userId")).longValue();

        String expenseBody = """
                {"amountPaise":500,"description":"Snacks","splitType":"EQUAL",
                 "expenseDate":"2026-12-01","participantUserIds":[%d]}""".formatted(userId);

        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/v1/groups/" + groupId + "/expenses").header("Authorization", "Bearer " + token)
                            .header("Idempotency-Key", "retry-key-1")
                            .contentType(MediaType.APPLICATION_JSON).content(expenseBody))
                    .andExpect(jsonPath("$.id", notNullValue()));
        }

        mvc.perform(get("/api/v1/groups/" + groupId + "/expenses").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void exactSplitThatDoesNotSumToAmountIsRejected() throws Exception {
        String token = signupAndGetToken("Eli", "eli-flow@example.com");
        String groupRes = mvc.perform(post("/api/v1/groups").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Exact test"}"""))
                .andReturn().getResponse().getContentAsString();
        Long groupId = ((Integer) JsonPath.read(groupRes, "$.id")).longValue();
        Long userId = ((Integer) JsonPath.read(groupRes, "$.members[0].userId")).longValue();

        mvc.perform(post("/api/v1/groups/" + groupId + "/expenses").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountPaise":500,"description":"Bad split","splitType":"EXACT",
                                 "expenseDate":"2026-12-01",
                                 "exactShares":[{"userId":%d,"amountPaise":200}]}""".formatted(userId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }
}
