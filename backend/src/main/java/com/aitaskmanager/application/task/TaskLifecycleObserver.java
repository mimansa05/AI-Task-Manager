package com.aitaskmanager.application.task;

import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskStatus;
import java.util.UUID;

/**
 * Receives task lifecycle callbacks within the active write transaction.
 */
public interface TaskLifecycleObserver {

    void onTaskCreated(Task created);

    void onTaskUpdated(Task previous, Task updated);

    void onTaskStatusChanged(UUID ownerId, UUID taskId, TaskStatus fromStatus, TaskStatus toStatus);

    void onTaskDeleted(UUID ownerId, UUID taskId);
}
