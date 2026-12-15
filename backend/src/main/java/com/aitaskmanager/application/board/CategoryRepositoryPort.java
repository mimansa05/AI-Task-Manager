package com.aitaskmanager.application.board;

import com.aitaskmanager.domain.board.Category;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepositoryPort {

    Category save(Category category);

    Optional<Category> findByIdAndOwnerId(UUID categoryId, UUID ownerId);

    Optional<Category> findByOwnerAndNormalizedName(UUID ownerId, String normalizedName);

    List<Category> findAllByOwner(UUID ownerId);

    boolean deleteByIdAndOwnerId(UUID categoryId, UUID ownerId);
}
