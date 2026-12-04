package com.smartmart.auth.service;

/** The email service refused a message or could not be reached. */
public class MailNotSentException extends RuntimeException {

    public MailNotSentException(String message, Throwable cause) {
        super(message, cause);
    }
}
