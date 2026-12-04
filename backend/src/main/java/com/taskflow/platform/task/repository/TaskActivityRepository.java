package com.taskflow.platform.task.repository;

import com.taskflow.platform.task.entity.TaskActivity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskActivityRepository extends JpaRepository<TaskActivity, Long> {

    @EntityGraph(attributePaths = "operator")
    List<TaskActivity> findByTaskIdOrderByCreatedAtAsc(Long taskId);
}
