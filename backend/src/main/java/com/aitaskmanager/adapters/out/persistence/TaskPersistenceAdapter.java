package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.TaskEntity;
import com.aitaskmanager.application.board.TaskCategoryClearPort;
import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskStatus;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owner-scoped PostgreSQL persistence adapter for tasks with strict optimistic version checks.
 */
@Repository
public class TaskPersistenceAdapter implements TaskRepositoryPort, TaskCategoryClearPort {

    private final SpringDataTaskRepository repository;

    public TaskPersistenceAdapter(SpringDataTaskRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public Task save(Task task) {
        Optional<TaskEntity> existingOpt = repository.findByIdAndOwnerId(task.id(), task.ownerId());
        if (existingOpt.isPresent()) {
            TaskEntity entity = existingOpt.get();
            if (entity.getVersion() != task.version()) {
                throw new ObjectOptimisticLockingFailureException(TaskEntity.class, task.id());
            }
            entity.applyUpdate(task);
            return repository.saveAndFlush(entity).toDomain();
        }
        return repository.saveAndFlush(TaskEntity.fromDomain(task)).toDomain();
    }

    @Override
    public Optional<Task> findByIdAndOwnerId(UUID taskId, UUID ownerId) {
        return repository.findByIdAndOwnerId(taskId, ownerId).map(TaskEntity::toDomain);
    }

    @Override
    public TaskPage findAllByOwner(UUID ownerId, TaskFilter filter, int page, int size) {
        Specification<TaskEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("ownerId"), ownerId));
            if (filter != null) {
                if (filter.status() != null) {
                    predicates.add(cb.equal(root.get("status"), filter.status()));
                }
                if (filter.priority() != null) {
                    predicates.add(cb.equal(root.get("priority"), filter.priority()));
                }
                if (filter.categoryId() != null) {
                    predicates.add(cb.equal(root.get("categoryId"), filter.categoryId()));
                } else if (Boolean.TRUE.equals(filter.uncategorized())) {
                    predicates.add(cb.isNull(root.get("categoryId")));
                }
                if (Boolean.TRUE.equals(filter.overdue()) && filter.now() != null) {
                    predicates.add(cb.notEqual(root.get("status"), TaskStatus.DONE));
                    predicates.add(cb.isNotNull(root.get("dueAt")));
                    predicates.add(cb.lessThan(root.get("dueAt"), filter.now()));
                }
                if (filter.searchQuery() != null && !filter.searchQuery().isBlank()) {
                    String pattern = "%" + filter.searchQuery().toLowerCase() + "%";
                    predicates.add(cb.or(
                            cb.like(cb.lower(root.get("title")), pattern),
                            cb.like(cb.lower(cb.coalesce(root.get("details"), "")), pattern)));
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        PageRequest pageable = PageRequest.of(page, size,
                Sort.by(Sort.Order.asc("dueAt").nullsLast(), Sort.Order.desc("createdAt")));
        Page<TaskEntity> result = repository.findAll(spec, pageable);
        return new TaskPage(
                result.getContent().stream().map(TaskEntity::toDomain).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    @Override
    @Transactional
    public boolean deleteByIdAndOwnerId(UUID taskId, UUID ownerId) {
        return repository.deleteByIdAndOwnerId(taskId, ownerId) > 0;
    }

    @Override
    @Transactional
    public void clearCategoryFromTasks(UUID ownerId, UUID categoryId) {
        repository.clearCategoryForOwner(ownerId, categoryId);
    }
}
