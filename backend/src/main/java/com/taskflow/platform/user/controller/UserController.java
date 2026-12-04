package com.taskflow.platform.user.controller;

import com.taskflow.platform.common.ApiResponse;
import com.taskflow.platform.common.PageResult;
import com.taskflow.platform.log.aspect.LogOperation;
import com.taskflow.platform.user.dto.ResetPasswordRequest;
import com.taskflow.platform.user.dto.RoleResponse;
import com.taskflow.platform.user.dto.UserBrief;
import com.taskflow.platform.user.dto.UserCreateRequest;
import com.taskflow.platform.user.dto.UserQuery;
import com.taskflow.platform.user.dto.UserResponse;
import com.taskflow.platform.user.dto.UserUpdateRequest;
import com.taskflow.platform.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/options")
    public ApiResponse<List<UserBrief>> options() {
        return ApiResponse.success(userService.activeOptions());
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public ApiResponse<PageResult<UserResponse>> query(UserQuery query) {
        return ApiResponse.success(userService.query(query));
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public ApiResponse<List<RoleResponse>> roles() {
        return ApiResponse.success(userService.roles());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @LogOperation(module = "成员管理", action = "新增成员")
    public ApiResponse<UserResponse> create(@Valid @RequestBody UserCreateRequest request) {
        return ApiResponse.success("成员创建成功", userService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @LogOperation(module = "成员管理", action = "编辑成员")
    public ApiResponse<UserResponse> update(@PathVariable Long id,
                                            @Valid @RequestBody UserUpdateRequest request) {
        return ApiResponse.success("成员信息已更新", userService.update(id, request));
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @LogOperation(module = "成员管理", action = "重置密码")
    public ApiResponse<Void> resetPassword(@PathVariable Long id,
                                           @Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(id, request);
        return ApiResponse.success();
    }
}
