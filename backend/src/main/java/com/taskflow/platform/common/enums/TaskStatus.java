package com.taskflow.platform.common.enums;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 任务状态及其允许的流转路径。
 */
public enum TaskStatus {
    TODO("待处理"),
    IN_PROGRESS("进行中"),
    IN_REVIEW("待验收"),
    DONE("已完成"),
    CANCELLED("已取消");

    private static final Map<TaskStatus, Set<TaskStatus>> TRANSITIONS;

    static {
        Map<TaskStatus, Set<TaskStatus>> transitions = new EnumMap<>(TaskStatus.class);
        transitions.put(TODO, EnumSet.of(IN_PROGRESS, CANCELLED));
        transitions.put(IN_PROGRESS, EnumSet.of(TODO, IN_REVIEW, CANCELLED));
        transitions.put(IN_REVIEW, EnumSet.of(IN_PROGRESS, DONE, CANCELLED));
        transitions.put(DONE, EnumSet.of(IN_PROGRESS));
        transitions.put(CANCELLED, EnumSet.of(TODO));
        TRANSITIONS = Collections.unmodifiableMap(transitions);
    }

    private final String label;

    TaskStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public Set<TaskStatus> allowedTargets() {
        return TRANSITIONS.get(this);
    }

    public boolean canTransitionTo(TaskStatus target) {
        return target != null && target != this && TRANSITIONS.get(this).contains(target);
    }

    public boolean isFinished() {
        return this == DONE || this == CANCELLED;
    }
}
