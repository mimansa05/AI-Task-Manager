package com.aitaskmanager.application.analytics;

import com.aitaskmanager.domain.board.TaskStatusEvent;
import com.aitaskmanager.domain.task.Task;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AnalyticsQueryPort {

    List<Task> findTasksForOwner(UUID ownerId);

    List<TaskStatusEvent> findStatusEventsForOwnerUpTo(UUID ownerId, Instant endInclusive);
}
