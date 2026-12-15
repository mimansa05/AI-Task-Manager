package com.aitaskmanager.application.auth;

import com.aitaskmanager.domain.auth.EmailMessageType;

public interface EmailGateway {

    void send(EmailDispatchCommand command);

    record EmailDispatchCommand(
            String recipientEmail,
            EmailMessageType messageType,
            String subject,
            String bodyText) {
    }

    final class EmailDeliveryException extends RuntimeException {
        private final String errorCode;
        private final boolean retryable;

        public EmailDeliveryException(String errorCode, boolean retryable, Throwable cause) {
            super(errorCode, cause);
            this.errorCode = errorCode;
            this.retryable = retryable;
        }

        public String getErrorCode() {
            return errorCode;
        }

        public boolean isRetryable() {
            return retryable;
        }
    }
}
