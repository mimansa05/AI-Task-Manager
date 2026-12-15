package com.aitaskmanager.application.board;

import java.util.UUID;

public interface TaskCategoryClearPort {

    void clearCategoryFromTasks(UUID ownerId, UUID categoryId);
}
