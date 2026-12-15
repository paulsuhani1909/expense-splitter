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

import com.splitter.notify.EmailSender;
import com.splitter.notify.LoggingEmailSender;
import com.splitter.notify.ReminderService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReminderIntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    EmailSender emailSender;
    @Autowired
    ReminderService reminders;
    TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(mvc);
    }

    private long mailsTo(String email) {
        return ((LoggingEmailSender) emailSender).sentMessages().stream().filter(m -> m.to().equals(email)).count();
    }

    @Test
    void theTestsRunWithTheLoggingSenderSoNothingIsEverReallyEmailed() {
        assertTrue(emailSender instanceof LoggingEmailSender);
    }

    @Test
    void aDebtorIsRemindedOncePerWeekNotOncePerRun() throws Exception {
        Person asha = api.signup("Asha", "rem-asha@example.com");
        Person ben = api.signup("Ben", "rem-ben@example.com");
        Long group = api.createGroup(asha, "Flat", ben);
        api.createExpense(group, asha, 40000, "Groceries", "2026-12-01", asha, ben);

        LocalDate today = LocalDate.now(Dates.APP_ZONE);
        reminders.sendDebtReminders(today);
        reminders.sendDebtReminders(today);
        reminders.sendDebtReminders(today);

        assertEquals(1, mailsTo("rem-ben@example.com"));
        assertEquals(0, mailsTo("rem-asha@example.com"));
        String body = ((LoggingEmailSender) emailSender).sentMessages().stream()
                .filter(m -> m.to().equals("rem-ben@example.com")).findFirst().orElseThrow().body();
        assertTrue(body.contains("200.00"), body);
    }

    @Test
    void optingOutStopsReminders() throws Exception {
        Person asha = api.signup("Asha", "rem2-asha@example.com");
        Person ben = api.signup("Ben", "rem2-ben@example.com");
        Long group = api.createGroup(asha, "Flat", ben);
        api.createExpense(group, asha, 40000, "Groceries", "2026-12-01", asha, ben);

        mvc.perform(patch("/api/v1/users/me").header("Authorization", ben.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"emailReminders\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailReminders").value(false));

        reminders.sendDebtReminders(LocalDate.now(Dates.APP_ZONE));
        assertEquals(0, mailsTo("rem2-ben@example.com"));
    }

    @Test
    void theMonthlySummaryCoversLastMonthAndIsSentOnce() throws Exception {
        Person asha = api.signup("Asha", "rem3-asha@example.com");
        Person ben = api.signup("Ben", "rem3-ben@example.com");
        Long group = api.createGroup(asha, "Flat", ben);
        LocalDate today = LocalDate.now(Dates.APP_ZONE);
        String lastMonth = YearMonth.from(today).minusMonths(1).atDay(10).toString();
        api.createExpense(group, asha, 60000, "Wifi", lastMonth, asha, ben);

        reminders.sendMonthlySummaries(today);
        reminders.sendMonthlySummaries(today);

        assertEquals(1, mailsTo("rem3-asha@example.com"));
        assertEquals(1, mailsTo("rem3-ben@example.com"));
    }

    @Test
    void aGroupWithNoSpendingLastMonthGetsNoSummary() throws Exception {
        Person asha = api.signup("Asha", "rem4-asha@example.com");
        api.createGroup(asha, "Quiet");
        reminders.sendMonthlySummaries(LocalDate.now(Dates.APP_ZONE));
        assertEquals(0, mailsTo("rem4-asha@example.com"));
    }
}
