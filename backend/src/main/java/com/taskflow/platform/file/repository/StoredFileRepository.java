package com.taskflow.platform.file.repository;

import com.taskflow.platform.file.entity.StoredFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long>,
        JpaSpecificationExecutor<StoredFile> {

    long countByTaskId(Long taskId);

    @Modifying
    @Query("update StoredFile f set f.task = null where f.task.id = :taskId")
    void detachFromTask(@Param("taskId") Long taskId);
}
