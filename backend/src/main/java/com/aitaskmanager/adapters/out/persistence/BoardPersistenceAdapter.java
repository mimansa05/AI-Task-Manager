package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.CategoryEntity;
import com.aitaskmanager.adapters.out.persistence.entity.TaskStatusEventEntity;
import com.aitaskmanager.application.board.CategoryRepositoryPort;
import com.aitaskmanager.application.board.TaskStatusEventRepositoryPort;
import com.aitaskmanager.domain.board.Category;
import com.aitaskmanager.domain.board.TaskStatusEvent;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owner-scoped persistence adapters for categories and task status history events.
 */
@Repository
public class BoardPersistenceAdapter implements CategoryRepositoryPort, TaskStatusEventRepositoryPort {

    private final SpringDataCategoryRepository categoryRepository;
    private final SpringDataTaskStatusEventRepository statusEventRepository;

    public BoardPersistenceAdapter(
            SpringDataCategoryRepository categoryRepository,
            SpringDataTaskStatusEventRepository statusEventRepository) {
        this.categoryRepository = categoryRepository;
        this.statusEventRepository = statusEventRepository;
    }

    @Override
    @Transactional
    public Category save(Category category) {
        return categoryRepository.saveAndFlush(CategoryEntity.fromDomain(category)).toDomain();
    }

    @Override
    public Optional<Category> findByIdAndOwnerId(UUID categoryId, UUID ownerId) {
        return categoryRepository.findByIdAndOwnerId(categoryId, ownerId).map(CategoryEntity::toDomain);
    }

    @Override
    public Optional<Category> findByOwnerAndNormalizedName(UUID ownerId, String normalizedName) {
        return categoryRepository.findByOwnerIdAndNormalizedName(ownerId, normalizedName)
                .map(CategoryEntity::toDomain);
    }

    @Override
    public List<Category> findAllByOwner(UUID ownerId) {
        return categoryRepository.findAllByOwnerIdOrderByNameAsc(ownerId).stream()
                .map(CategoryEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public boolean deleteByIdAndOwnerId(UUID categoryId, UUID ownerId) {
        return categoryRepository.deleteByIdAndOwnerId(categoryId, ownerId) > 0;
    }

    @Override
    @Transactional
    public TaskStatusEvent save(TaskStatusEvent event) {
        return statusEventRepository.save(TaskStatusEventEntity.fromDomain(event)).toDomain();
    }

    @Override
    public List<TaskStatusEvent> findByOwnerAndChangedAtBetween(UUID ownerId, Instant from, Instant to) {
        return statusEventRepository.findByOwnerIdAndChangedAtBetweenOrderByChangedAtAsc(ownerId, from, to)
                .stream()
                .map(TaskStatusEventEntity::toDomain)
                .toList();
    }
}
