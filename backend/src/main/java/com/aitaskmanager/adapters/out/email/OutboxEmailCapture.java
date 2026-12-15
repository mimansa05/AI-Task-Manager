package com.aitaskmanager.adapters.out.email;

import com.aitaskmanager.application.auth.EmailGateway.EmailDispatchCommand;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Test-profile capture sink for verifying dispatched verification, reset, and reminder emails.
 */
@Component
@Profile("test")
public class OutboxEmailCapture {

    private final List<EmailDispatchCommand> sent = Collections.synchronizedList(new ArrayList<>());

    public void record(EmailDispatchCommand command) {
        sent.add(command);
    }

    public List<EmailDispatchCommand> all() {
        synchronized (sent) {
            return List.copyOf(sent);
        }
    }

    public String lastBody() {
        synchronized (sent) {
            if (sent.isEmpty()) {
                return "";
            }
            return sent.getLast().bodyText();
        }
    }

    public void clear() {
        sent.clear();
    }
}
