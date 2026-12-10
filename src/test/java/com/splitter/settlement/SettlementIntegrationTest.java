package com.splitter.settlement;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Walks the whole week-3 flow against a real (in-memory) database: two roommates, an expense, a
 * settlement that is created and then confirmed, and the UPI link that pays it.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SettlementIntegrationTest {

    @Autowired
    MockMvc mvc;

    private String token(String name, String email) throws Exception {
        String res = mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","email":"%s","password":"password123"}""".formatted(name, email)))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.accessToken");
    }

    private Long userId(String token) throws Exception {
        String res = mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        return ((Integer) JsonPath.read(res, "$.id")).longValue();
    }

    private Long createGroupAndAddMember(String ownerToken, String ownerEmailForBen, Long benId, String benEmail)
            throws Exception {
        String groupRes = mvc.perform(post("/api/v1/groups").header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"Settle test"}"""))
                .andReturn().getResponse().getContentAsString();
        Long groupId = ((Integer) JsonPath.read(groupRes, "$.id")).longValue();
        mvc.perform(post("/api/v1/groups/" + groupId + "/members").header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + benEmail + "\"}"))
                .andExpect(status().isOk());
        return groupId;
    }

    @Test
    void settlementLifecycle_createThenConfirmUpdatesBalances() throws Exception {
        String ashaToken = token("Asha", "asha-settle@example.com");
        String benToken = token("Ben", "ben-settle@example.com");
        Long ashaId = userId(ashaToken);
        Long benId = userId(benToken);
        Long groupId = createGroupAndAddMember(ashaToken, null, benId, "ben-settle@example.com");

        // Asha pays 1000, split equally -> Ben owes Asha 500.
        mvc.perform(post("/api/v1/groups/" + groupId + "/expenses").header("Authorization", "Bearer " + ashaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(("""
                                {"amountPaise":1000,"description":"Rent","splitType":"EQUAL",
                                 "expenseDate":"2026-12-01","participantUserIds":[%d,%d]}""")
                                .formatted(ashaId, benId)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/groups/" + groupId + "/balances").header("Authorization", "Bearer " + ashaToken))
                .andExpect(jsonPath("$[?(@.userId == " + benId + ")].netBalancePaise").value(-500));

        // Ben records that he paid Asha back outside the app.
        String settlementRes = mvc.perform(post("/api/v1/groups/" + groupId + "/settlements")
                        .header("Authorization", "Bearer " + benToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toUserId\":" + ashaId + ",\"amountPaise\":500}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        Long settlementId = ((Integer) JsonPath.read(settlementRes, "$.id")).longValue();

        // Balance is unchanged until Asha confirms she actually received it.
        mvc.perform(get("/api/v1/groups/" + groupId + "/balances").header("Authorization", "Bearer " + ashaToken))
                .andExpect(jsonPath("$[?(@.userId == " + benId + ")].netBalancePaise").value(-500));

        // Ben cannot confirm his own settlement -- only the recipient can.
        mvc.perform(post("/api/v1/settlements/" + settlementId + "/confirm")
                        .header("Authorization", "Bearer " + benToken))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/settlements/" + settlementId + "/confirm")
                        .header("Authorization", "Bearer " + ashaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mvc.perform(get("/api/v1/groups/" + groupId + "/balances").header("Authorization", "Bearer " + ashaToken))
                .andExpect(jsonPath("$[?(@.userId == " + benId + ")].netBalancePaise").value(0))
                .andExpect(jsonPath("$[?(@.userId == " + ashaId + ")].netBalancePaise").value(0));

        // Confirming again is harmless (idempotent), not an error.
        mvc.perform(post("/api/v1/settlements/" + settlementId + "/confirm")
                        .header("Authorization", "Bearer " + ashaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void upiLinkNeedsRecipientUpiIdAndOnlyThePayerCanFetchIt() throws Exception {
        String ashaToken = token("Cara", "cara-settle@example.com");
        String benToken = token("Dev", "dev-settle@example.com");
        Long ashaId = userId(ashaToken);
        Long benId = userId(benToken);
        Long groupId = createGroupAndAddMember(ashaToken, null, benId, "dev-settle@example.com");

        String settlementRes = mvc.perform(post("/api/v1/groups/" + groupId + "/settlements")
                        .header("Authorization", "Bearer " + benToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toUserId\":" + ashaId + ",\"amountPaise\":1250}"))
                .andReturn().getResponse().getContentAsString();
        Long settlementId = ((Integer) JsonPath.read(settlementRes, "$.id")).longValue();

        // Asha (the recipient) has no UPI id yet.
        mvc.perform(get("/api/v1/settlements/" + settlementId + "/upi-link")
                        .header("Authorization", "Bearer " + benToken))
                .andExpect(status().isBadRequest());

        mvc.perform(patch("/api/v1/users/me").header("Authorization", "Bearer " + ashaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"upiId":"cara@okbank"}"""))
                .andExpect(status().isOk());

        // Someone other than the payer cannot fetch the link.
        mvc.perform(get("/api/v1/settlements/" + settlementId + "/upi-link")
                        .header("Authorization", "Bearer " + ashaToken))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/settlements/" + settlementId + "/upi-link")
                        .header("Authorization", "Bearer " + benToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url", startsWith("upi://pay?pa=cara%40okbank")))
                .andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.containsString("am=12.50")));
    }

    @Test
    void simplifyReducesAChainToOnePayment() throws Exception {
        String a = token("A", "a-simplify@example.com");
        String b = token("B", "b-simplify@example.com");
        String c = token("C", "c-simplify@example.com");
        Long aId = userId(a);
        Long bId = userId(b);
        Long cId = userId(c);

        String groupRes = mvc.perform(post("/api/v1/groups").header("Authorization", "Bearer " + a)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"Chain"}"""))
                .andReturn().getResponse().getContentAsString();
        Long groupId = ((Integer) JsonPath.read(groupRes, "$.id")).longValue();
        mvc.perform(post("/api/v1/groups/" + groupId + "/members").header("Authorization", "Bearer " + a)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"b-simplify@example.com\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/groups/" + groupId + "/members").header("Authorization", "Bearer " + a)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"c-simplify@example.com\"}"))
                .andExpect(status().isOk());

        // B pays 300 for something only A used -> A owes B 300.
        mvc.perform(post("/api/v1/groups/" + groupId + "/expenses").header("Authorization", "Bearer " + a)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(("""
                                {"amountPaise":300,"description":"A's share","splitType":"EXACT",
                                 "expenseDate":"2026-12-01","paidBy":%d,
                                 "exactShares":[{"userId":%d,"amountPaise":300}]}""")
                                .formatted(bId, aId)))
                .andExpect(status().isCreated());

        // C pays 300 for something only B used -> B owes C 300. Net: B is now at zero.
        mvc.perform(post("/api/v1/groups/" + groupId + "/expenses").header("Authorization", "Bearer " + a)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(("""
                                {"amountPaise":300,"description":"B's share","splitType":"EXACT",
                                 "expenseDate":"2026-12-01","paidBy":%d,
                                 "exactShares":[{"userId":%d,"amountPaise":300}]}""")
                                .formatted(cId, bId)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/groups/" + groupId + "/simplify").header("Authorization", "Bearer " + a))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payments.length()").value(1))
                .andExpect(jsonPath("$.payments[0].fromUserId").value(aId))
                .andExpect(jsonPath("$.payments[0].toUserId").value(cId))
                .andExpect(jsonPath("$.payments[0].amountPaise").value(300));
    }

    @Test
    void settlementIdempotencyKeyPreventsDuplicate() throws Exception {
        String a = token("Eli", "eli-settle@example.com");
        String b = token("Fay", "fay-settle@example.com");
        Long aId = userId(a);
        Long bId = userId(b);
        Long groupId = createGroupAndAddMember(a, null, bId, "fay-settle@example.com");

        String body = "{\"toUserId\":" + aId + ",\"amountPaise\":200}";
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/v1/groups/" + groupId + "/settlements")
                            .header("Authorization", "Bearer " + b)
                            .header("Idempotency-Key", "settle-retry-1")
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(jsonPath("$.id", notNullValue()));
        }
        mvc.perform(get("/api/v1/groups/" + groupId + "/settlements").header("Authorization", "Bearer " + a))
                .andExpect(jsonPath("$.length()").value(1));
    }
}
