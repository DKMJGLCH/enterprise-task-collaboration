package com.taskflow.platform.file.dto;

import com.taskflow.platform.file.entity.StoredFile;
import org.springframework.core.io.Resource;

public record FileDownload(StoredFile file, Resource resource) {
}
