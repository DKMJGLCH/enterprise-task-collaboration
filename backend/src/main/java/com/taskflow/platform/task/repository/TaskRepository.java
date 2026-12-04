package com.taskflow.platform.task.repository;

import com.taskflow.platform.task.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    Optional<Task> findByIdAndDeletedFalse(Long id);

    long countByDeletedFalse();

    @Query(value = """
            SELECT t.status, COUNT(*)
            FROM task t
            WHERE t.deleted = 0
              AND (:scopeUserId IS NULL OR t.creator_id = :scopeUserId OR t.assignee_id = :scopeUserId)
            GROUP BY t.status
            """, nativeQuery = true)
    List<Object[]> countByStatusForScope(@Param("scopeUserId") Long scopeUserId);

    @Query(value = """
            SELECT t.priority, COUNT(*)
            FROM task t
            WHERE t.deleted = 0
              AND (:scopeUserId IS NULL OR t.creator_id = :scopeUserId OR t.assignee_id = :scopeUserId)
            GROUP BY t.priority
            """, nativeQuery = true)
    List<Object[]> countByPriorityForScope(@Param("scopeUserId") Long scopeUserId);

    @Query(value = """
            SELECT DATE(t.created_at), COUNT(*)
            FROM task t
            WHERE t.deleted = 0
              AND t.created_at >= :start
              AND (:scopeUserId IS NULL OR t.creator_id = :scopeUserId OR t.assignee_id = :scopeUserId)
            GROUP BY DATE(t.created_at)
            ORDER BY DATE(t.created_at)
            """, nativeQuery = true)
    List<Object[]> countCreatedTrend(@Param("start") LocalDateTime start,
                                     @Param("scopeUserId") Long scopeUserId);

    @Query(value = """
            SELECT DATE(t.completed_at), COUNT(*)
            FROM task t
            WHERE t.deleted = 0
              AND t.status = 'DONE'
              AND t.completed_at IS NOT NULL
              AND t.completed_at >= :start
              AND (:scopeUserId IS NULL OR t.creator_id = :scopeUserId OR t.assignee_id = :scopeUserId)
            GROUP BY DATE(t.completed_at)
            ORDER BY DATE(t.completed_at)
            """, nativeQuery = true)
    List<Object[]> countCompletedTrend(@Param("start") LocalDateTime start,
                                       @Param("scopeUserId") Long scopeUserId);

    @Query(value = """
            SELECT u.id, u.real_name, u.avatar, COUNT(t.id),
                   COALESCE(SUM(CASE WHEN t.status = 'DONE' THEN 1 ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN t.status IN ('TODO', 'IN_PROGRESS', 'IN_REVIEW') THEN 1 ELSE 0 END), 0)
            FROM sys_user u
            LEFT JOIN task t ON t.assignee_id = u.id AND t.deleted = 0
            WHERE u.status = 1
            GROUP BY u.id, u.real_name, u.avatar
            ORDER BY COUNT(t.id) DESC, u.id ASC
            LIMIT 8
            """, nativeQuery = true)
    List<Object[]> workloadByAssignee();

    @Query(value = """
            SELECT u.id, u.real_name, u.avatar, COUNT(t.id),
                   COALESCE(SUM(CASE WHEN t.status = 'DONE' THEN 1 ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN t.status IN ('TODO', 'IN_PROGRESS', 'IN_REVIEW') THEN 1 ELSE 0 END), 0)
            FROM sys_user u
            LEFT JOIN task t ON t.assignee_id = u.id AND t.deleted = 0
            WHERE u.id = :userId
            GROUP BY u.id, u.real_name, u.avatar
            """, nativeQuery = true)
    List<Object[]> workloadForUser(@Param("userId") Long userId);

    @Query(value = """
            SELECT COUNT(*)
            FROM task t
            WHERE t.deleted = 0
              AND t.due_date IS NOT NULL
              AND t.due_date < :now
              AND t.status IN ('TODO', 'IN_PROGRESS', 'IN_REVIEW')
              AND (:scopeUserId IS NULL OR t.creator_id = :scopeUserId OR t.assignee_id = :scopeUserId)
            """, nativeQuery = true)
    long countOverdueForScope(@Param("now") LocalDateTime now,
                              @Param("scopeUserId") Long scopeUserId);
}
