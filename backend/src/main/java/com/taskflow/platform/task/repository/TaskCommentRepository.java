package com.taskflow.platform.task.repository;

import com.taskflow.platform.task.entity.TaskComment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    @EntityGraph(attributePaths = "user")
    List<TaskComment> findByTaskIdOrderByCreatedAtAsc(Long taskId);

    long countByTaskId(Long taskId);

    @EntityGraph(attributePaths = "user")
    Optional<TaskComment> findByIdAndTaskId(Long id, Long taskId);
}
