package com.taskflow.platform.file.dto;

import com.taskflow.platform.file.entity.StoredFile;
import com.taskflow.platform.user.dto.UserBrief;
import com.taskflow.platform.user.dto.UserResponse;

import java.time.LocalDateTime;

public record FileResponse(
        Long id,
        String originalName,
        String contentType,
        Long sizeBytes,
        String storageType,
        Long taskId,
        String taskNo,
        UserBrief uploader,
        String downloadUrl,
        LocalDateTime createdAt
) {
    public static FileResponse from(StoredFile file) {
        return new FileResponse(
                file.getId(),
                file.getOriginalName(),
                file.getContentType(),
                file.getSizeBytes(),
                file.getStorageType(),
                file.getTask() == null ? null : file.getTask().getId(),
                file.getTask() == null ? null : file.getTask().getTaskNo(),
                UserResponse.brief(file.getUploader()),
                "/api/files/" + file.getId() + "/download",
                file.getCreatedAt()
        );
    }
}
