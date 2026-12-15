package com.aitaskmanager.bootstrap.config;

import com.aitaskmanager.application.board.BoardService;
import com.aitaskmanager.application.board.CategoryRepositoryPort;
import com.aitaskmanager.application.board.TaskCategoryClearPort;
import com.aitaskmanager.application.board.TaskStatusEventRepositoryPort;
import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.application.task.TaskService;
import java.time.Clock;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BoardConfiguration {

    @Bean
    public BoardService boardService(
            CategoryRepositoryPort categoryRepository,
            TaskRepositoryPort taskRepository,
            TaskCategoryClearPort taskCategoryClearPort,
            TaskStatusEventRepositoryPort statusEventRepository,
            Clock clock) {
        return new BoardService(
                categoryRepository, taskRepository, taskCategoryClearPort, statusEventRepository, clock);
    }

    @Bean
    public SmartInitializingSingleton wireBoardTaskService(BoardService boardService, TaskService taskService) {
        return () -> boardService.attachTaskService(taskService);
    }
}
