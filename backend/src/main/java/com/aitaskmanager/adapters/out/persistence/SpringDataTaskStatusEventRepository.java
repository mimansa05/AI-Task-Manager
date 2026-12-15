package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.TaskStatusEventEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataTaskStatusEventRepository extends JpaRepository<TaskStatusEventEntity, UUID> {

    List<TaskStatusEventEntity> findByOwnerIdAndChangedAtBetweenOrderByChangedAtAsc(
            UUID ownerId, Instant from, Instant to);
}
