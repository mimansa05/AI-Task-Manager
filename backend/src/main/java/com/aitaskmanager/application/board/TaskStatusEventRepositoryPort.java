package com.aitaskmanager.application.board;

import com.aitaskmanager.domain.board.TaskStatusEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TaskStatusEventRepositoryPort {

    TaskStatusEvent save(TaskStatusEvent event);

    List<TaskStatusEvent> findByOwnerAndChangedAtBetween(UUID ownerId, Instant from, Instant to);
}
