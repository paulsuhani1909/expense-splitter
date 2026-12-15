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
class ReceiptIntegrationTest {

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    @Autowired
    MockMvc mvc;
    TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(mvc);
    }

    private org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder upload(Long expenseId, Person who, byte[] bytes, String name) {
        return (org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder)
                multipart("/api/v1/expenses/" + expenseId + "/receipt")
                        .file(new MockMultipartFile("file", name, "application/octet-stream", bytes))
                        .header("Authorization", who.bearer());
    }

    @Test
    void uploadViewAndDeleteAReceipt() throws Exception {
        Person asha = api.signup("Asha", "rcpt-asha@example.com");
        Person ben = api.signup("Ben", "rcpt-ben@example.com");
        Long group = api.createGroup(asha, "Flat", ben);
        Long expense = api.createExpense(group, asha, 9900, "Pizza", "2026-12-03", asha, ben);

        mvc.perform(upload(expense, asha, PNG, "../../evil.png"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andExpect(jsonPath("$.sizeBytes").value(PNG.length));

        // Any member can look at it; headers keep the browser from treating it as anything but an image.
        mvc.perform(get("/api/v1/expenses/" + expense + "/receipt").header("Authorization", ben.bearer()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Type", startsWith("image/png")))
                .andExpect(content().bytes(PNG));

        mvc.perform(get("/api/v1/groups/" + group + "/expenses").header("Authorization", asha.bearer()))
                .andExpect(jsonPath("$.items[0].hasReceipt").value(true));

        mvc.perform(delete("/api/v1/expenses/" + expense + "/receipt").header("Authorization", asha.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/expenses/" + expense + "/receipt").header("Authorization", asha.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void filesThatAreNotImagesOrPdfsAreRejectedWhateverTheyAreCalled() throws Exception {
        Person asha = api.signup("Asha", "rcpt2-asha@example.com");
        Long group = api.createGroup(asha, "Solo");
        Long expense = api.createExpense(group, asha, 1000, "Tea", "2026-12-03", asha);
        mvc.perform(upload(expense, asha, "<html><script>alert(1)</script></html>".getBytes(), "receipt.png"))
                .andExpect(status().isBadRequest());
        mvc.perform(upload(expense, asha, new byte[0], "empty.png"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void filesOverTwoMegabytesAreRejected() throws Exception {
        Person asha = api.signup("Asha", "rcpt3-asha@example.com");
        Long group = api.createGroup(asha, "Solo");
        Long expense = api.createExpense(group, asha, 1000, "Tea", "2026-12-03", asha);
        byte[] big = new byte[2 * 1024 * 1024 + 10];
        System.arraycopy(PNG, 0, big, 0, PNG.length);
        int code = mvc.perform(upload(expense, asha, big, "big.png")).andReturn().getResponse().getStatus();
        assertTrue(code == 400 || code == 413, "expected 400 or 413 but was " + code);
    }

    @Test
    void outsidersCannotSeeOrChangeReceipts_andOnlyThePayerCanAttach() throws Exception {
        Person asha = api.signup("Asha", "rcpt4-asha@example.com");
        Person ben = api.signup("Ben", "rcpt4-ben@example.com");
        Person eve = api.signup("Eve", "rcpt4-eve@example.com");
        Long group = api.createGroup(asha, "Flat", ben);
        Long expense = api.createExpense(group, ben, 5000, "Gas", "2026-12-03", asha, ben);

        mvc.perform(upload(expense, eve, PNG, "x.png")).andExpect(status().isForbidden());
        // Asha created the group so she is an admin and may attach; Ben paid so he may too.
        mvc.perform(upload(expense, ben, PNG, "x.png")).andExpect(status().is2xxSuccessful());
        mvc.perform(get("/api/v1/expenses/" + expense + "/receipt").header("Authorization", eve.bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/expenses/" + expense + "/receipt").header("Authorization", eve.bearer()))
                .andExpect(status().isForbidden());
    }
}
