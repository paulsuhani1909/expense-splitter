package com.splitter.notify;

/** Anything that can send a plain-text email. Throws a RuntimeException if the email could not be sent. */
public interface EmailSender {

    /**
     * @param dedupeKey optional: a provider that supports it uses this so a retried send is not delivered twice
     */
    void send(String to, String subject, String textBody, String dedupeKey);
}
