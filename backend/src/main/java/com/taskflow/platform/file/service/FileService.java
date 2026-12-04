package com.taskflow.platform.file.service;

import com.taskflow.platform.common.PageResult;
import com.taskflow.platform.common.exception.BusinessException;
import com.taskflow.platform.config.AppProperties;
import com.taskflow.platform.file.dto.FileDownload;
import com.taskflow.platform.file.dto.FileQuery;
import com.taskflow.platform.file.dto.FileResponse;
import com.taskflow.platform.file.entity.StoredFile;
import com.taskflow.platform.file.repository.StoredFileRepository;
import com.taskflow.platform.file.storage.StorageService;
import com.taskflow.platform.security.SecurityUtils;
import com.taskflow.platform.security.UserPrincipal;
import com.taskflow.platform.task.entity.Task;
import com.taskflow.platform.task.entity.TaskActivity;
import com.taskflow.platform.task.repository.TaskActivityRepository;
import com.taskflow.platform.task.service.TaskService;
import com.taskflow.platform.user.entity.User;
import com.taskflow.platform.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileService {

    private final StoredFileRepository fileRepository;
    private final TaskService taskService;
    private final TaskActivityRepository activityRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final AppProperties appProperties;

    @Transactional
    public FileResponse upload(MultipartFile file, Long taskId) {
        UserPrincipal principal = SecurityUtils.requireUser();
        validateFile(file);
        String originalName = sanitizeFilename(file.getOriginalFilename());
        String extension = extensionOf(originalName);
        Task task = taskId == null ? null : taskService.requireAccessibleEntity(taskId);
        User uploader = userRepository.findById(principal.getId())
                .orElseThrow(() -> BusinessException.unauthorized("账号不存在"));

        StorageService.StoredObject stored = storageService.store(file, extension);
        try {
            StoredFile entity = StoredFile.builder()
                    .originalName(originalName)
                    .storedKey(stored.key())
                    .contentType(resolveContentType(file.getContentType()))
                    .sizeBytes(stored.size())
                    .storageType(storageService.type())
                    .task(task)
                    .uploader(uploader)
                    .build();
            fileRepository.save(entity);
            if (task != null) {
                recordUploadActivity(task, uploader, originalName);
            }
            return FileResponse.from(entity);
        } catch (RuntimeException ex) {
            storageService.delete(stored.key());
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public PageResult<FileResponse> list(FileQuery query) {
        UserPrincipal principal = SecurityUtils.requireUser();
        if (query.getTaskId() != null) {
            taskService.requireAccessibleEntity(query.getTaskId());
        }
        Specification<StoredFile> specification = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query.getTaskId() != null) {
                predicates.add(cb.equal(root.get("task").get("id"), query.getTaskId()));
            } else if (!principal.isAdminOrManager()) {
                predicates.add(cb.equal(root.get("uploader").get("id"), principal.getId()));
            }
            if (StringUtils.hasText(query.getKeyword())) {
                String pattern = "%" + query.getKeyword().trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.like(cb.lower(root.get("originalName")), pattern));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        PageRequest pageable = PageRequest.of(query.safePage() - 1, query.safeSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<StoredFile> page = fileRepository.findAll(specification, pageable);
        return PageResult.of(page.map(FileResponse::from));
    }

    @Transactional(readOnly = true)
    public FileDownload download(Long id) {
        StoredFile file = requireFile(id);
        UserPrincipal principal = SecurityUtils.requireUser();
        if (!canAccessFile(file, principal)) {
            throw BusinessException.forbidden("你没有权限下载该文件");
        }
        try {
            return new FileDownload(file, storageService.load(file.getStoredKey()));
        } catch (IllegalStateException ex) {
            throw BusinessException.notFound("文件不存在或已被清理");
        }
    }

    @Transactional
    public void delete(Long id) {
        StoredFile file = requireFile(id);
        UserPrincipal principal = SecurityUtils.requireUser();
        boolean owner = file.getUploader().getId().equals(principal.getId());
        if (!owner && !principal.isAdminOrManager()) {
            throw BusinessException.forbidden("只能删除自己上传的文件");
        }
        String storedKey = file.getStoredKey();
        fileRepository.delete(file);
        storageService.delete(storedKey);
    }

    private StoredFile requireFile(Long id) {
        return fileRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("文件不存在"));
    }

    private boolean canAccessFile(StoredFile file, UserPrincipal principal) {
        if (principal.isAdminOrManager() || file.getUploader().getId().equals(principal.getId())) {
            return true;
        }
        return file.getTask() != null && taskService.canAccess(file.getTask(), principal);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest("请选择要上传的文件");
        }
        if (file.getSize() > appProperties.getStorage().getMaxFileSize().toBytes()) {
            throw new BusinessException(org.springframework.http.HttpStatus.PAYLOAD_TOO_LARGE,
                    "文件大小超过 " + appProperties.getStorage().getMaxFileSize().toMegabytes() + "MB 限制");
        }
        String originalName = sanitizeFilename(file.getOriginalFilename());
        String extension = extensionOf(originalName);
        List<String> allowed = appProperties.getStorage().getAllowedExtensions();
        if (allowed == null || allowed.stream().noneMatch(item -> item.equalsIgnoreCase(extension))) {
            throw BusinessException.badRequest("不支持该文件类型，允许：" + String.join("、", allowed == null ? List.of() : allowed));
        }
    }

    private String sanitizeFilename(String originalFilename) {
        if (!StringUtils.hasText(originalFilename)) {
            return "unnamed";
        }
        String normalized = originalFilename.replace('\\', '/');
        normalized = normalized.substring(normalized.lastIndexOf('/') + 1);
        normalized = normalized.replaceAll("[\\p{Cntrl}]", "").trim();
        if (!StringUtils.hasText(normalized) || ".".equals(normalized) || "..".equals(normalized)) {
            return "unnamed";
        }
        if (normalized.length() > 200) {
            String extension = extensionOf(normalized);
            normalized = normalized.substring(0, 180) + "." + extension;
        }
        return normalized;
    }

    private String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            throw BusinessException.badRequest("文件缺少扩展名");
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private String resolveContentType(String contentType) {
        if (!StringUtils.hasText(contentType) || contentType.length() > 120) {
            return "application/octet-stream";
        }
        return contentType;
    }

    private void recordUploadActivity(Task task, User uploader, String filename) {
        TaskActivity activity = TaskActivity.builder()
                .taskId(task.getId())
                .operator(uploader)
                .action("FILE_UPLOADED")
                .detail("上传了文件 " + filename)
                .build();
        activityRepository.save(activity);
    }
}
