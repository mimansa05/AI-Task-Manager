package com.aitaskmanager.application.task;

import java.util.UUID;

/**
 * Verifies category ownership and resolves display labels for task views.
 */
public interface CategoryOwnershipValidator {

    void verifyCategoryOwned(UUID ownerId, UUID categoryId);

    String resolveCategoryName(UUID ownerId, UUID categoryId);
}
