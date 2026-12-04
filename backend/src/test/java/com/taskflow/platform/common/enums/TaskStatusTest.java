package com.taskflow.platform.common.enums;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

class TaskStatusTest {

    @Test
    void shouldAllowOnlyConfiguredTransitions() {
        assertThat(TaskStatus.TODO.canTransitionTo(TaskStatus.IN_PROGRESS)).isTrue();
        assertThat(TaskStatus.IN_PROGRESS.canTransitionTo(TaskStatus.IN_REVIEW)).isTrue();
        assertThat(TaskStatus.IN_REVIEW.canTransitionTo(TaskStatus.DONE)).isTrue();
        assertThat(TaskStatus.DONE.canTransitionTo(TaskStatus.IN_PROGRESS)).isTrue();
        assertThat(TaskStatus.CANCELLED.canTransitionTo(TaskStatus.TODO)).isTrue();

        assertThat(TaskStatus.TODO.canTransitionTo(TaskStatus.DONE)).isFalse();
        assertThat(TaskStatus.DONE.canTransitionTo(TaskStatus.IN_REVIEW)).isFalse();
        assertThat(TaskStatus.TODO.canTransitionTo(TaskStatus.TODO)).isFalse();
        assertThat(TaskStatus.TODO.canTransitionTo(null)).isFalse();
    }

    @Test
    void shouldExposeAllowedTargetsAndFinishedStates() {
        assertThat(TaskStatus.TODO.allowedTargets())
                .containsExactlyInAnyOrderElementsOf(EnumSet.of(TaskStatus.IN_PROGRESS, TaskStatus.CANCELLED));
        assertThat(TaskStatus.DONE.isFinished()).isTrue();
        assertThat(TaskStatus.CANCELLED.isFinished()).isTrue();
        assertThat(TaskStatus.IN_REVIEW.isFinished()).isFalse();
    }
}
