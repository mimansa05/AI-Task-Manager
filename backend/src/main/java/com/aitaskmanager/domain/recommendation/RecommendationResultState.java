package com.aitaskmanager.domain.recommendation;

/**
 * Non-sensitive state of a stored AI recommendation generation run.
 */
public enum RecommendationResultState {
    READY,
    EMPTY_ELIGIBLE_TASKS,
    NOT_GENERATED
}
