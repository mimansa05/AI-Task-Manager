package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.UserNotificationEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataUserNotificationRepository extends JpaRepository<UserNotificationEntity, UUID> {

    boolean existsByReminderId(UUID reminderId);

    Optional<UserNotificationEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

    Page<UserNotificationEntity> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId, Pageable pageable);

    Page<UserNotificationEntity> findByOwnerIdAndReadAtIsNullOrderByCreatedAtDesc(UUID ownerId, Pageable pageable);

    long countByOwnerIdAndReadAtIsNull(UUID ownerId);

    @Modifying
    @Query("update UserNotificationEntity n set n.readAt = :readAt where n.ownerId = :ownerId and n.readAt is null")
    int markAllRead(@Param("ownerId") UUID ownerId, @Param("readAt") Instant readAt);
}
