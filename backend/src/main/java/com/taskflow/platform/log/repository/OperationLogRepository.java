package com.taskflow.platform.log.repository;

import com.taskflow.platform.log.entity.OperationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface OperationLogRepository extends JpaRepository<OperationLog, Long>,
        JpaSpecificationExecutor<OperationLog> {

    @Query("select distinct l.module from OperationLog l order by l.module")
    List<String> findDistinctModules();
}
