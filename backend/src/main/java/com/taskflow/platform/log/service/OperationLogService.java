package com.taskflow.platform.log.service;

import com.taskflow.platform.common.PageResult;
import com.taskflow.platform.log.dto.LogQuery;
import com.taskflow.platform.log.dto.LogResponse;
import com.taskflow.platform.log.entity.OperationLog;
import com.taskflow.platform.log.repository.OperationLogRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OperationLogService {

    private final OperationLogRepository logRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void save(OperationLog operationLog) {
        logRepository.save(operationLog);
    }

    @Transactional(readOnly = true)
    public PageResult<LogResponse> query(LogQuery query) {
        Specification<OperationLog> specification = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(query.getKeyword())) {
                String pattern = "%" + query.getKeyword().trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("username")), pattern),
                        cb.like(cb.lower(root.get("action")), pattern),
                        cb.like(cb.lower(root.get("requestUri")), pattern)
                ));
            }
            if (StringUtils.hasText(query.getModule())) {
                predicates.add(cb.equal(root.get("module"), query.getModule()));
            }
            if (query.getSuccess() != null) {
                predicates.add(cb.equal(root.get("success"), query.getSuccess()));
            }
            if (query.getStartDate() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"),
                        query.getStartDate().atStartOfDay()));
            }
            if (query.getEndDate() != null) {
                predicates.add(cb.lessThan(root.get("createdAt"),
                        query.getEndDate().plusDays(1).atStartOfDay()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        PageRequest pageable = PageRequest.of(query.safePage() - 1, query.safeSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<OperationLog> page = logRepository.findAll(specification, pageable);
        return PageResult.of(page.map(LogResponse::from));
    }

    @Transactional(readOnly = true)
    public List<String> modules() {
        return logRepository.findDistinctModules();
    }
}
