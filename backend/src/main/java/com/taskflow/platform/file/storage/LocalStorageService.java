package com.taskflow.platform.file.storage;

import com.taskflow.platform.config.AppProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class LocalStorageService implements StorageService {

    private static final DateTimeFormatter MONTH_PATH = DateTimeFormatter.ofPattern("yyyy/MM");
    private final AppProperties appProperties;
    private Path root;

    @PostConstruct
    void initialize() {
        try {
            root = Paths.get(appProperties.getStorage().getLocation()).toAbsolutePath().normalize();
            Files.createDirectories(root);
            log.info("Local file storage initialized at {}", root);
        } catch (IOException ex) {
            throw new IllegalStateException("无法初始化文件存储目录", ex);
        }
    }

    @Override
    public StoredObject store(MultipartFile file, String extension) {
        try (InputStream inputStream = file.getInputStream()) {
            return storeStream(inputStream, file.getSize(), extension);
        } catch (IOException ex) {
            throw new IllegalStateException("文件写入失败", ex);
        }
    }

    @Override
    public StoredObject store(byte[] content, String extension) {
        try (InputStream inputStream = new java.io.ByteArrayInputStream(content)) {
            return storeStream(inputStream, content.length, extension);
        } catch (IOException ex) {
            throw new IllegalStateException("文件写入失败", ex);
        }
    }

    private StoredObject storeStream(InputStream inputStream, long size, String extension) throws IOException {
        String month = LocalDate.now().format(MONTH_PATH);
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        String key = month + "/" + storedName;
        Path target = resolveSafely(key);
        Files.createDirectories(target.getParent());
        Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
        return new StoredObject(key, size);
    }

    @Override
    public Resource load(String storageKey) {
        Path path = resolveSafely(storageKey);
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("文件不存在或已被清理");
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolveSafely(storageKey));
        } catch (IOException ex) {
            log.warn("Failed to delete stored file {}: {}", storageKey, ex.getMessage());
        }
    }

    @Override
    public String type() {
        return "LOCAL";
    }

    private Path resolveSafely(String key) {
        Path resolved = root.resolve(key).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("非法的文件存储路径");
        }
        return resolved;
    }
}
