package com.taskflow.platform.file.storage;

import com.taskflow.platform.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalStorageServiceTest {

    @TempDir
    Path tempDir;

    private LocalStorageService storageService;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.getStorage().setLocation(tempDir.resolve("uploads").toString());
        storageService = new LocalStorageService(properties);
        storageService.initialize();
    }

    @Test
    void shouldStoreLoadAndDeleteFileSafely() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "季度复盘.pdf", "application/pdf",
                "taskflow-demo".getBytes(StandardCharsets.UTF_8));

        StorageService.StoredObject stored = storageService.store(file, "pdf");
        assertThat(stored.key()).endsWith(".pdf");
        assertThat(stored.key()).doesNotContain("季度复盘");
        assertThat(Files.exists(tempDir.resolve("uploads").resolve(stored.key()))).isTrue();

        Resource resource = storageService.load(stored.key());
        assertThat(resource.getInputStream().readAllBytes())
                .isEqualTo("taskflow-demo".getBytes(StandardCharsets.UTF_8));

        storageService.delete(stored.key());
        assertThat(Files.exists(tempDir.resolve("uploads").resolve(stored.key()))).isFalse();
    }

    @Test
    void shouldRejectPathTraversal() {
        assertThatThrownBy(() -> storageService.load("../../etc/passwd"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
