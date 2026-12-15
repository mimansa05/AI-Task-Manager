package com.aitaskmanager.application.recommendation;

import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AiRecommendationGateway {

    List<SuggestedTask> recommend(List<TaskCandidate> candidates);

    record TaskCandidate(
            UUID taskId,
            String title,
            String details,
            TaskPriority priority,
            TaskStatus status,
            Instant dueAt,
            boolean overdue) {
    }

    record SuggestedTask(
            UUID taskId,
            int rank,
            String reason) {
    }
}
