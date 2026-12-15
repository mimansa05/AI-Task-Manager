package com.aitaskmanager.adapters.out.email;

import com.aitaskmanager.application.auth.EmailGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Transactional email adapter delegating to Spring Mail SMTP when enabled or test capture in test mode.
 */
@Component
public class SmtpEmailGateway implements EmailGateway {

    private static final Logger LOG = LoggerFactory.getLogger(SmtpEmailGateway.class);

    private final JavaMailSender mailSender;
    private final OutboxEmailCapture testCapture;
    private final boolean enabled;
    private final String fromAddress;

    public SmtpEmailGateway(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            ObjectProvider<OutboxEmailCapture> testCaptureProvider,
            @Value("${app.email.enabled:false}") boolean enabled,
            @Value("${app.email.from-address:no-reply@ai-task-manager.local}") String fromAddress) {
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.testCapture = testCaptureProvider.getIfAvailable();
        this.enabled = enabled;
        this.fromAddress = fromAddress;
    }

    @Override
    public void send(EmailDispatchCommand command) {
        if (!enabled) {
            if (testCapture != null) {
                testCapture.record(command);
            } else {
                LOG.debug("Email delivery disabled; suppressed messageType={}", command.messageType());
            }
            return;
        }
        if (mailSender == null) {
            throw new EmailDeliveryException("MAIL_SENDER_UNCONFIGURED", false, null);
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(command.recipientEmail());
            message.setSubject(command.subject());
            message.setText(command.bodyText());
            mailSender.send(message);
        } catch (MailAuthenticationException ex) {
            throw new EmailDeliveryException("SMTP_AUTH_FAILED", false, ex);
        } catch (MailException ex) {
            throw new EmailDeliveryException("SMTP_TRANSIENT_FAILURE", true, ex);
        }
    }
}
