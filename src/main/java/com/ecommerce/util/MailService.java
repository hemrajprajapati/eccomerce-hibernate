package com.ecommerce.util;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import com.ecommerce.common.config.AppConfig;

/**
 * Sends email over SMTP in the background, so checkout never waits for (or fails because of) the mail server.
 *
 * <p>Settings, from environment variables or .env, read once at startup:
 * SMTP_HOST, SMTP_PORT (default 587), SMTP_USERNAME, SMTP_PASSWORD, SMTP_STARTTLS (default true),
 * SMTP_SSL (default false, use true for port 465), MAIL_FROM (default SMTP_USERNAME), MAIL_FROM_NAME.
 * For Gmail use an App Password; for testing, a sandbox inbox such as Mailtrap works well.</p>
 *
 * <p>Without SMTP_HOST, emails are not sent: their content is written to the server log instead.</p>
 */
public final class MailService {

    private static final Logger LOG = Logger.getLogger(MailService.class.getName());

    private static final String HOST = AppConfig.get("SMTP_HOST", null);
    private static final boolean SSL = AppConfig.getBoolean("SMTP_SSL", false);
    private static final boolean STARTTLS = AppConfig.getBoolean("SMTP_STARTTLS", true);
    private static final String PORT = AppConfig.get("SMTP_PORT", SSL ? "465" : "587");
    private static final String USERNAME = AppConfig.get("SMTP_USERNAME", null);
    private static final String PASSWORD = AppConfig.get("SMTP_PASSWORD", null);
    private static final String FROM = AppConfig.get("MAIL_FROM", USERNAME);
    private static final String FROM_NAME = AppConfig.get("MAIL_FROM_NAME", "ShopEase");

    private static final ExecutorService SENDER = Executors.newSingleThreadExecutor(_task -> {
        Thread _thread = new Thread(_task, "mail-sender");
        _thread.setDaemon(true);
        return _thread;
    });

    private MailService() {
    }

    public static boolean isConfigured() {
        return HOST != null;
    }

    /** Queues an email with an HTML body and a plain-text alternative. Never throws. */
    public static void sendAsync(String to, String subject, String html, String text) {
        if (to == null || to.isBlank()) return;
        if (!isConfigured()) {
            LOG.info("SMTP not configured; email NOT sent.\nTo: " + to + "\nSubject: " + subject + "\n\n" + text);
            return;
        }
        SENDER.submit(() -> {
            try {
                send(to, subject, html, text);
                LOG.info("Email sent to " + to + ": " + subject);
            } catch (MessagingException | UnsupportedEncodingException | RuntimeException _exception) {
                LOG.log(Level.WARNING, "Email to " + to + " failed: " + subject, _exception);
            }
        });
    }

    private static void send(String to, String subject, String html, String text)
            throws MessagingException, UnsupportedEncodingException {
        Properties props = new Properties();
        props.put("mail.smtp.host", HOST);
        props.put("mail.smtp.port", PORT);
        props.put("mail.smtp.auth", String.valueOf(USERNAME != null));
        props.put("mail.smtp.starttls.enable", String.valueOf(!SSL && STARTTLS));
        props.put("mail.smtp.ssl.enable", String.valueOf(SSL));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "15000");
        props.put("mail.smtp.writetimeout", "15000");

        Session session = USERNAME == null ? Session.getInstance(props) : Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(USERNAME, PASSWORD);
            }
        });

        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(FROM, FROM_NAME, StandardCharsets.UTF_8.name()));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to));
        message.setSubject(subject, StandardCharsets.UTF_8.name());

        MimeBodyPart plain = new MimeBodyPart();
        plain.setText(text, StandardCharsets.UTF_8.name());
        MimeBodyPart rich = new MimeBodyPart();
        rich.setContent(html, "text/html; charset=UTF-8");
        MimeMultipart body = new MimeMultipart("alternative");
        body.addBodyPart(plain); // least preferred first
        body.addBodyPart(rich);
        message.setContent(body);

        Transport.send(message);
    }
}
