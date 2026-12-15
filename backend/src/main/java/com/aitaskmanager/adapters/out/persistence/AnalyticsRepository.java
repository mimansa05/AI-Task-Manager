package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.TaskEntity;
import com.aitaskmanager.adapters.out.persistence.entity.TaskStatusEventEntity;
import com.aitaskmanager.application.analytics.AnalyticsQueryPort;
import com.aitaskmanager.domain.board.TaskStatusEvent;
import com.aitaskmanager.domain.task.Task;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/**
 * Owner-scoped PostgreSQL analytics queries over live tasks and status events.
 */
@Repository
public class AnalyticsRepository implements AnalyticsQueryPort {

    private final EntityManager entityManager;

    public AnalyticsRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<Task> findTasksForOwner(UUID ownerId) {
        return entityManager.createQuery(
                        "select t from TaskEntity t where t.ownerId = :ownerId",
                        TaskEntity.class)
                .setParameter("ownerId", ownerId)
                .getResultList()
                .stream()
                .map(TaskEntity::toDomain)
                .toList();
    }

    @Override
    public List<TaskStatusEvent> findStatusEventsForOwnerUpTo(UUID ownerId, Instant endInclusive) {
        return entityManager.createQuery(
                        "select e from TaskStatusEventEntity e "
                                + "where e.ownerId = :ownerId and e.changedAt <= :endInclusive "
                                + "order by e.changedAt asc",
                        TaskStatusEventEntity.class)
                .setParameter("ownerId", ownerId)
                .setParameter("endInclusive", endInclusive)
                .getResultList()
                .stream()
                .map(TaskStatusEventEntity::toDomain)
                .toList();
    }
}
