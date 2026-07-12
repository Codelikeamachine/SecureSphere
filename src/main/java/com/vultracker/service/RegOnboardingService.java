package com.vultracker.service;

import com.vultracker.exception.ValidationException;
import com.vultracker.model.AppUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

import static com.vultracker.util.Constants.*;

@Service
public class RegOnboardingService {

    private static final Logger logger = LoggerFactory.getLogger(RegOnboardingService.class);
    private final JavaMailSender mailSender;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${app.mail.from:no-reply@vultracker.local}")
    private String mailFrom;

    @Value("${app.auth.temporary-password-length:12}")
    private int temporaryPasswordLength;

    public RegOnboardingService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public String issueTemporaryPassword(AppUser user) {
        try {
            String temporaryPassword = generateTemporaryPassword();
            sendTemporaryPasswordEmail(user, temporaryPassword);
            return temporaryPassword;
        } catch (MailException e) {
            throw new ValidationException("Unable to deliver temporary password email", EMAIL_DELIVERY_FAILED);
        }
    }

    private String generateTemporaryPassword() {
        try {
            int length = Math.max(8, temporaryPasswordLength);
            StringBuilder generated = new StringBuilder(length);
            for (int i = 0; i < length; i++) {
                int index = secureRandom.nextInt(PASSWORD_CHARS.length());
                generated.append(PASSWORD_CHARS.charAt(index));
            }
            return generated.toString();
        } catch (Exception e) {
            throw new ValidationException("Unable to generate temporary password", TEMP_PASSWORD_GENERATION_FAILED);
        }
    }

    private void sendTemporaryPasswordEmail(AppUser user, String temporaryPassword) {
        if (!mailEnabled) {
            logger.warn("Mail is disabled. Temporary password for user '{}' is: {}", user.getUsername(), temporaryPassword);
            return;
        }

        try {
            SimpleMailMessage message = getSimpleMailMessage(user, temporaryPassword);
            mailSender.send(message);
        } catch (MailException ex) {
            throw new ValidationException("Unable to deliver temporary password email", EMAIL_DELIVERY_FAILED);
        }
    }

    private SimpleMailMessage getSimpleMailMessage(AppUser user, String temporaryPassword) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject("VulTracker temporary password");
        message.setText("Hello " + user.getUsername() + ",\n\n"
                + "Your account has been created.\n"
                + "Temporary password: " + temporaryPassword + "\n\n"
                + "Sign in with this password and set a new one immediately.\n"
                + "If you did not request this account, contact your administrator.");
        return message;
    }
}

