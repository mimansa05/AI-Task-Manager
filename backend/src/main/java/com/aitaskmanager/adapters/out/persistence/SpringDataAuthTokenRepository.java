package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.AuthTokenEntity;
import com.aitaskmanager.domain.auth.TokenPurpose;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataAuthTokenRepository extends JpaRepository<AuthTokenEntity, UUID> {

    Optional<AuthTokenEntity> findByTokenHashAndPurpose(byte[] tokenHash, TokenPurpose purpose);

    @Modifying
    @Query("update AuthTokenEntity t set t.consumedAt = :consumedAt "
            + "where t.userId = :userId and t.purpose = :purpose and t.consumedAt is null")
    void invalidateOutstanding(
            @Param("userId") UUID userId,
            @Param("purpose") TokenPurpose purpose,
            @Param("consumedAt") Instant consumedAt);
}
