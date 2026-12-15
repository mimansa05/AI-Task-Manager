package com.aitaskmanager.bootstrap.config;

import com.aitaskmanager.application.task.CategoryOwnershipValidator;
import com.aitaskmanager.application.task.TaskLifecycleObserver;
import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.application.task.TaskService;
import java.time.Clock;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TaskConfiguration {

    @Bean
    public TaskService taskService(
            TaskRepositoryPort taskRepository,
            Clock clock,
            ObjectProvider<CategoryOwnershipValidator> categoryValidator,
            List<TaskLifecycleObserver> observers) {
        return new TaskService(
                taskRepository,
                clock,
                categoryValidator.getIfAvailable(),
                observers);
    }
}
