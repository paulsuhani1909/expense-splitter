package com.splitter.notify;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * The default sender: it does not send anything, it writes the email to the server log. That makes the whole
 * reminder flow runnable (and visible in the Render logs) before any email account exists. It also keeps the
 * last 100 messages in memory so tests can check what would have been sent.
 */
public class LoggingEmailSender implements EmailSender {

    public record SentEmail(String to, String subject, String body) {
    }

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);
    private static final int KEEP = 100;

    private final List<SentEmail> sent = new ArrayList<>();

    @Override
    public void send(String to, String subject, String textBody, String dedupeKey) {
        log.info("EMAIL (log only, no provider configured) to={} subject=\"{}\"\n{}", to, subject, textBody);
        synchronized (sent) {
            sent.add(new SentEmail(to, subject, textBody));
            if (sent.size() > KEEP) {
                sent.remove(0);
            }
        }
    }

    public List<SentEmail> sentMessages() {
        synchronized (sent) {
            return new ArrayList<>(sent);
        }
    }
}
