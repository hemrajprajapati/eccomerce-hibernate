package com.ecommerce.util;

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

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Sends email over SMTP in the background, so checkout never waits for (or fails because of) the mail server.
 *
 * <p>Settings (environment variable, -D property or oauth.properties):
 * SMTP_HOST, SMTP_PORT (default 587), SMTP_USERNAME, SMTP_PASSWORD, SMTP_STARTTLS (default true),
 * SMTP_SSL (default false, use true for port 465), MAIL_FROM (default SMTP_USERNAME), MAIL_FROM_NAME.
 * For Gmail use an App Password; for testing, a sandbox inbox such as Mailtrap works well.</p>
 *
 * <p>Without SMTP_HOST, emails are not sent: their content is written to the server log instead.</p>
 */
public final class MailService {

    private static final Logger LOG = Logger.getLogger(MailService.class.getName());
    private static final ExecutorService SENDER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mail-sender");
        t.setDaemon(true);
        return t;
    });

    private MailService() {
    }

    public static boolean isConfigured() {
        return OAuthSettings.get("SMTP_HOST") != null;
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
            } catch (MessagingException | UnsupportedEncodingException | RuntimeException e) {
                LOG.log(Level.WARNING, "Email to " + to + " failed: " + subject, e);
            }
        });
    }

    private static void send(String to, String subject, String html, String text)
            throws MessagingException, UnsupportedEncodingException {
        String user = OAuthSettings.get("SMTP_USERNAME");
        String password = OAuthSettings.get("SMTP_PASSWORD");
        boolean ssl = "true".equalsIgnoreCase(OAuthSettings.get("SMTP_SSL"));

        Properties props = new Properties();
        props.put("mail.smtp.host", OAuthSettings.get("SMTP_HOST"));
        props.put("mail.smtp.port", orDefault(OAuthSettings.get("SMTP_PORT"), ssl ? "465" : "587"));
        props.put("mail.smtp.auth", String.valueOf(user != null));
        props.put("mail.smtp.starttls.enable", String.valueOf(!ssl && !"false".equalsIgnoreCase(OAuthSettings.get("SMTP_STARTTLS"))));
        props.put("mail.smtp.ssl.enable", String.valueOf(ssl));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "15000");
        props.put("mail.smtp.writetimeout", "15000");

        Session session = user == null ? Session.getInstance(props) : Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(user, password);
            }
        });

        MimeMessage message = new MimeMessage(session);
        String from = orDefault(OAuthSettings.get("MAIL_FROM"), user);
        message.setFrom(new InternetAddress(from, orDefault(OAuthSettings.get("MAIL_FROM_NAME"), "ShopEase"),
                StandardCharsets.UTF_8.name()));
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

    private static String orDefault(String value, String fallback) {
        return value == null ? fallback : value;
    }
}
