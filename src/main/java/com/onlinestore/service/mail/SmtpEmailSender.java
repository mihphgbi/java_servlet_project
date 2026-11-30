package com.onlinestore.service.mail;

import com.onlinestore.config.MailConfig;
import com.onlinestore.exception.EmailDeliveryException;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Properties;

public class SmtpEmailSender implements EmailSender {
    private static final int SMTP_TIMEOUT_MILLIS = 10_000;

    private final MailConfig config;

    public SmtpEmailSender(MailConfig config) {
        this.config = config;
    }

    @Override
    public void sendVerificationEmail(
            String recipientEmail,
            String recipientName,
            String verificationUrl
    ) {
        if (!config.isConfigured()) {
            throw new EmailDeliveryException("SMTP chưa được cấu hình.");
        }

        try {
            MimeMessage message = new MimeMessage(createSession());
            message.setFrom(new InternetAddress(
                    config.fromEmail(),
                    config.fromName(),
                    StandardCharsets.UTF_8.name()
            ));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(recipientEmail));
            message.setSubject("Xác minh tài khoản Serein", StandardCharsets.UTF_8.name());
            message.setSentDate(new Date());
            message.setText(buildMessage(recipientName, verificationUrl), StandardCharsets.UTF_8.name());
            Transport.send(message);
        } catch (MessagingException | UnsupportedEncodingException exception) {
            throw new EmailDeliveryException("Không thể gửi email xác minh.", exception);
        }
    }

    private Session createSession() {
        Properties properties = new Properties();
        properties.setProperty("mail.smtp.host", config.host());
        properties.setProperty("mail.smtp.port", Integer.toString(config.port()));
        properties.setProperty("mail.smtp.auth", Boolean.toString(hasAuthentication()));
        properties.setProperty("mail.smtp.starttls.enable", Boolean.toString(config.startTls()));
        properties.setProperty("mail.smtp.starttls.required", Boolean.toString(config.startTls()));
        properties.setProperty("mail.smtp.ssl.enable", Boolean.toString(config.ssl()));
        properties.setProperty("mail.smtp.connectiontimeout", Integer.toString(SMTP_TIMEOUT_MILLIS));
        properties.setProperty("mail.smtp.timeout", Integer.toString(SMTP_TIMEOUT_MILLIS));
        properties.setProperty("mail.smtp.writetimeout", Integer.toString(SMTP_TIMEOUT_MILLIS));

        Authenticator authenticator = hasAuthentication() ? new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(config.username(), config.password());
            }
        } : null;
        return Session.getInstance(properties, authenticator);
    }

    private boolean hasAuthentication() {
        return !config.username().isBlank();
    }

    private String buildMessage(String recipientName, String verificationUrl) {
        return """
                Xin chào %s,

                Cảm ơn bạn đã đăng ký tài khoản tại Serein.
                Hãy mở liên kết dưới đây để xác minh email của bạn:

                %s

                Liên kết có hiệu lực trong 24 giờ và chỉ sử dụng được một lần.
                Nếu bạn không tạo tài khoản này, hãy bỏ qua email.

                Serein
                """.formatted(recipientName, verificationUrl);
    }
}
