package com.splitter.notify;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EmailConfig {

    private static final Logger log = LoggerFactory.getLogger(EmailConfig.class);

    /** Real sending only when RESEND_API_KEY is set; otherwise emails are written to the log. */
    @Bean
    EmailSender emailSender(@Value("${app.email.resend-api-key:}") String apiKey,
                            @Value("${app.email.from:Splitter <onboarding@resend.dev>}") String from) {
        if (apiKey == null || apiKey.isBlank()) {
            log.info("No RESEND_API_KEY set: emails will be written to the log instead of being sent");
            return new LoggingEmailSender();
        }
        log.info("Sending email through Resend from {}", from);
        return new ResendEmailSender(apiKey.trim(), from);
    }
}
