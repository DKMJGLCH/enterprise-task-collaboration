package com.taskflow.platform.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
public class UserCreateRequest {

    @NotBlank(message = "请输入登录账号")
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,32}$", message = "账号需为 3-32 位字母、数字或下划线")
    private String username;

    @NotBlank(message = "请输入初始密码")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,64}$", message = "密码需为 8-64 位且包含字母和数字")
    private String password;

    @NotBlank(message = "请输入姓名")
    @Size(max = 50, message = "姓名不能超过 50 个字符")
    private String realName;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱不能超过 100 个字符")
    private String email;

    @Size(max = 80, message = "部门不能超过 80 个字符")
    private String department;

    @Size(max = 80, message = "职位不能超过 80 个字符")
    private String jobTitle;

    private String avatar;

    @Min(value = 0, message = "状态值不正确")
    @Max(value = 1, message = "状态值不正确")
    private Integer status = 1;

    private Set<String> roleCodes = new HashSet<>();
}
