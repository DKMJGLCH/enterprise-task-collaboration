package com.taskflow.platform.file.storage;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface StorageService {

    StoredObject store(MultipartFile file, String extension);

    StoredObject store(byte[] content, String extension);

    Resource load(String storageKey);

    void delete(String storageKey);

    String type();

    record StoredObject(String key, long size) {
    }
}
