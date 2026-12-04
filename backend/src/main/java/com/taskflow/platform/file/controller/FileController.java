package com.taskflow.platform.file.controller;

import com.taskflow.platform.common.ApiResponse;
import com.taskflow.platform.common.PageResult;
import com.taskflow.platform.file.dto.FileDownload;
import com.taskflow.platform.file.dto.FileQuery;
import com.taskflow.platform.file.dto.FileResponse;
import com.taskflow.platform.file.service.FileService;
import com.taskflow.platform.log.aspect.LogOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @GetMapping
    @PreAuthorize("hasAuthority('FILE_VIEW')")
    public ApiResponse<PageResult<FileResponse>> list(FileQuery query) {
        return ApiResponse.success(fileService.list(query));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('FILE_UPLOAD')")
    @LogOperation(module = "文件中心", action = "上传文件")
    public ApiResponse<FileResponse> upload(@RequestParam("file") MultipartFile file,
                                            @RequestParam(value = "taskId", required = false) Long taskId) {
        return ApiResponse.success("文件上传成功", fileService.upload(file, taskId));
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("hasAuthority('FILE_VIEW')")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        FileDownload download = fileService.download(id);
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(download.file().getContentType());
        } catch (Exception ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        String disposition = ContentDisposition.attachment()
                .filename(download.file().getOriginalName(), StandardCharsets.UTF_8)
                .build()
                .toString();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(download.file().getSizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(download.resource());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FILE_DELETE')")
    @LogOperation(module = "文件中心", action = "删除文件")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        fileService.delete(id);
        return ApiResponse.success();
    }
}
