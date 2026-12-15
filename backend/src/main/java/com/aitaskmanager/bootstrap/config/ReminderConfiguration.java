package com.aitaskmanager.bootstrap.config;

import com.aitaskmanager.application.reminder.NotificationRepositoryPort;
import com.aitaskmanager.application.reminder.ReminderScheduleRepositoryPort;
import com.aitaskmanager.application.reminder.ReminderScheduleService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ReminderConfiguration {

    @Bean
    public ReminderScheduleService reminderScheduleService(
            ReminderScheduleRepositoryPort reminderRepository,
            NotificationRepositoryPort notificationRepository,
            Clock clock) {
        return new ReminderScheduleService(reminderRepository, notificationRepository, clock);
    }
}
