package com.taskflow.platform.user.service;

import com.taskflow.platform.common.PageResult;
import com.taskflow.platform.common.exception.BusinessException;
import com.taskflow.platform.security.SecurityUtils;
import com.taskflow.platform.security.UserPrincipal;
import com.taskflow.platform.user.dto.ResetPasswordRequest;
import com.taskflow.platform.user.dto.RoleResponse;
import com.taskflow.platform.user.dto.UserBrief;
import com.taskflow.platform.user.dto.UserCreateRequest;
import com.taskflow.platform.user.dto.UserQuery;
import com.taskflow.platform.user.dto.UserResponse;
import com.taskflow.platform.user.dto.UserUpdateRequest;
import com.taskflow.platform.user.entity.Role;
import com.taskflow.platform.user.entity.User;
import com.taskflow.platform.user.repository.RoleRepository;
import com.taskflow.platform.user.repository.UserRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final String ADMIN_ROLE = "ADMIN";
    private static final String MEMBER_ROLE = "MEMBER";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<UserBrief> activeOptions() {
        return userRepository.findAllByStatusOrderByRealNameAsc(1).stream()
                .map(UserResponse::brief)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResult<UserResponse> query(UserQuery query) {
        Specification<User> specification = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(query.getKeyword())) {
                String pattern = "%" + query.getKeyword().trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("username")), pattern),
                        cb.like(cb.lower(root.get("realName")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern),
                        cb.like(cb.lower(root.get("department")), pattern)
                ));
            }
            if (query.getStatus() != null) {
                predicates.add(cb.equal(root.get("status"), query.getStatus()));
            }
            if (StringUtils.hasText(query.getRoleCode())) {
                Join<User, Role> roleJoin = root.join("roles");
                predicates.add(cb.equal(roleJoin.get("code"), query.getRoleCode().trim().toUpperCase(Locale.ROOT)));
                criteriaQuery.distinct(true);
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        PageRequest pageable = PageRequest.of(query.safePage() - 1, query.safeSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<User> page = userRepository.findAll(specification, pageable);
        return PageResult.of(page.map(UserResponse::from));
    }

    @Transactional(readOnly = true)
    public List<RoleResponse> roles() {
        return roleRepository.findAllByOrderByIdAsc().stream()
                .map(role -> new RoleResponse(role.getId(), role.getCode(), role.getName(), role.getDescription()))
                .toList();
    }

    @Transactional
    public UserResponse create(UserCreateRequest request) {
        String username = request.getUsername().trim();
        if (userRepository.existsByUsername(username)) {
            throw BusinessException.conflict("该登录账号已存在");
        }
        User user = User.builder()
                .username(username)
                .password(passwordEncoder.encode(request.getPassword()))
                .realName(request.getRealName().trim())
                .email(trimToNull(request.getEmail()))
                .department(trimToNull(request.getDepartment()))
                .jobTitle(trimToNull(request.getJobTitle()))
                .avatar(trimToNull(request.getAvatar()))
                .status(request.getStatus() == null ? 1 : request.getStatus())
                .roles(resolveRoles(request.getRoleCodes(), true))
                .build();
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request) {
        User user = userRepository.findWithRolesById(id)
                .orElseThrow(() -> BusinessException.notFound("成员不存在"));
        UserPrincipal current = SecurityUtils.requireUser();
        int newStatus = request.getStatus() == null ? 1 : request.getStatus();
        Set<Role> newRoles = resolveRoles(request.getRoleCodes(), false);
        boolean self = current.getId().equals(id);
        if (self && newStatus == 0) {
            throw BusinessException.badRequest("不能停用自己的账号");
        }

        boolean wasActiveAdmin = user.isEnabled() && hasRole(user, ADMIN_ROLE);
        boolean willBeActiveAdmin = newStatus == 1 && newRoles.stream().anyMatch(role -> ADMIN_ROLE.equals(role.getCode()));
        if (wasActiveAdmin && !willBeActiveAdmin) {
            if (self) {
                throw BusinessException.badRequest("不能移除自己的管理员角色");
            }
            if (userRepository.countActiveAdmins() <= 1) {
                throw BusinessException.badRequest("系统必须保留至少一名启用状态的管理员");
            }
        }

        user.setRealName(request.getRealName().trim());
        user.setEmail(trimToNull(request.getEmail()));
        user.setDepartment(trimToNull(request.getDepartment()));
        user.setJobTitle(trimToNull(request.getJobTitle()));
        user.setAvatar(trimToNull(request.getAvatar()));
        user.setStatus(newStatus);
        user.getRoles().clear();
        user.getRoles().addAll(newRoles);
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public void resetPassword(Long id, ResetPasswordRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("成员不存在"));
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    private Set<Role> resolveRoles(Set<String> roleCodes, boolean defaultMember) {
        Set<String> normalized = new HashSet<>();
        if (roleCodes != null) {
            roleCodes.stream()
                    .filter(StringUtils::hasText)
                    .map(code -> code.trim().toUpperCase(Locale.ROOT))
                    .forEach(normalized::add);
        }
        if (normalized.isEmpty()) {
            if (defaultMember) {
                normalized.add(MEMBER_ROLE);
            } else {
                throw BusinessException.badRequest("请至少为成员选择一个角色");
            }
        }
        List<Role> roles = roleRepository.findByCodeIn(normalized);
        if (roles.size() != normalized.size()) {
            throw BusinessException.badRequest("包含无效的角色编码");
        }
        return new HashSet<>(roles);
    }

    private boolean hasRole(User user, String code) {
        return user.getRoles().stream().anyMatch(role -> code.equals(role.getCode()));
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
