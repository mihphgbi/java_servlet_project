package com.onlinestore.service.mail;

public interface EmailSender {
    void sendVerificationEmail(String recipientEmail, String recipientName, String verificationUrl);
}
