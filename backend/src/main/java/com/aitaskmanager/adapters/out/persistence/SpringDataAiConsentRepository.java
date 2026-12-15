package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.AiConsentEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataAiConsentRepository extends JpaRepository<AiConsentEntity, UUID> {
}
