package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.ChangePasswordRequest;
import com.bluemoon.backend.dto.CreateUserRequest;
import com.bluemoon.backend.dto.UserProfileResponse;
import com.bluemoon.backend.entity.Role;
import com.bluemoon.backend.entity.User;
import com.bluemoon.backend.entity.UserStatus;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.RoleRepository;
import com.bluemoon.backend.repository.UserRepository;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9._]{3,50}$");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public UserService(
        UserRepository userRepository,
        RoleRepository roleRepository,
        PasswordEncoder passwordEncoder,
        AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public UserProfileResponse createUser(CreateUserRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        String rawUsername = request == null ? null : request.username();
        String rawPassword = request == null ? null : request.password();
        String rawRole = request == null ? null : request.role();
        String rawFullName = request == null ? null : request.fullName();
        String rawPhone = request == null ? null : request.phone();

        String normalizedUsername = rawUsername == null ? "" : rawUsername.trim();
        if (normalizedUsername.isEmpty()) {
            fieldErrors.put("username", "Tên đăng nhập không được để trống.");
        } else if (!USERNAME_PATTERN.matcher(normalizedUsername).matches()) {
            fieldErrors.put("username", "Tên đăng nhập dài 3–50 ký tự, chỉ gồm chữ, số, dấu chấm hoặc gạch dưới.");
        }

        if (rawPassword == null || rawPassword.isEmpty()) {
            fieldErrors.put("password", "Mật khẩu không được để trống.");
        } else if (rawPassword.length() < 8) {
            fieldErrors.put("password", "Mật khẩu phải có tối thiểu 8 ký tự.");
        }

        String normalizedRoleCode = rawRole == null ? "" : rawRole.trim().toUpperCase(Locale.ROOT);
        Role role = null;
        if (normalizedRoleCode.isEmpty()) {
            fieldErrors.put("role", "Vai trò không được để trống.");
        } else {
            role = roleRepository.findWithPermissionsByCode(normalizedRoleCode).orElse(null);
            if (role == null) {
                fieldErrors.put("role", "Vai trò không hợp lệ.");
            }
        }

        String normalizedFullName = rawFullName == null ? "" : rawFullName.trim();
        if (normalizedFullName.isEmpty()) {
            fieldErrors.put("fullName", "Họ và tên không được để trống.");
        } else if (normalizedFullName.length() > 100) {
            fieldErrors.put("fullName", "Họ và tên không được vượt quá 100 ký tự.");
        }

        String normalizedPhone = null;
        if (rawPhone != null && !rawPhone.trim().isEmpty()) {
            normalizedPhone = rawPhone.trim();
            if (normalizedPhone.length() > 20) {
                fieldErrors.put("phone", "Số điện thoại không được vượt quá 20 ký tự.");
            }
        }

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin cấp tài khoản.", fieldErrors);
        }

        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw ApiException.conflict(
                "USERNAME_ALREADY_EXISTS",
                "Tên đăng nhập đã được sử dụng.",
                Map.of("username", "Vui lòng chọn tên đăng nhập khác.")
            );
        }

        User user = new User();
        user.setUsername(normalizedUsername);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setFullName(normalizedFullName);
        user.setPhone(normalizedPhone);
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);

        User saved;
        try {
            saved = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict(
                "USERNAME_ALREADY_EXISTS",
                "Tên đăng nhập đã được sử dụng.",
                Map.of("username", "Vui lòng chọn tên đăng nhập khác.")
            );
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("username", saved.getUsername());
        details.put("fullName", saved.getFullName());
        details.put("role", role.getCode());

        auditLogService.record(
            "USER_CREATE",
            "USER",
            String.valueOf(saved.getId()),
            "Cấp tài khoản nội bộ: " + saved.getUsername(),
            details
        );

        return AuthService.toUserProfile(saved);
    }

    @Transactional
    public void updatePasswordAndAudit(Long userId, ChangePasswordRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        String currentPassword = request == null ? null : request.currentPassword();
        String newPassword = request == null ? null : request.newPassword();
        String confirmPassword = request == null ? null : request.confirmPassword();

        if (currentPassword == null || currentPassword.isEmpty()) {
            fieldErrors.put("currentPassword", "Mật khẩu hiện tại không được để trống.");
        }
        if (newPassword == null || newPassword.isEmpty()) {
            fieldErrors.put("newPassword", "Mật khẩu mới không được để trống.");
        } else if (newPassword.length() < 8) {
            fieldErrors.put("newPassword", "Mật khẩu mới phải có tối thiểu 8 ký tự.");
        }
        if (confirmPassword == null || confirmPassword.isEmpty()) {
            fieldErrors.put("confirmPassword", "Mật khẩu xác nhận không được để trống.");
        } else if (newPassword != null && !Objects.equals(newPassword, confirmPassword)) {
            fieldErrors.put("confirmPassword", "Mật khẩu xác nhận không khớp với mật khẩu mới.");
        }

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin đổi mật khẩu.", fieldErrors);
        }

        User user = userRepository.findWithRoleAndPermissionsById(userId)
            .filter(u -> u.getStatus() == UserStatus.ACTIVE)
            .orElseThrow(() -> ApiException.unauthorized(
                "UNAUTHENTICATED",
                "Phiên đăng nhập không hợp lệ hoặc tài khoản không còn hoạt động."
            ));

        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw ApiException.badRequest("CURRENT_PASSWORD_INCORRECT", "Mật khẩu hiện tại không đúng.");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.saveAndFlush(user);

        auditLogService.record(
            "PASSWORD_CHANGE",
            "USER",
            String.valueOf(user.getId()),
            "Đổi mật khẩu tài khoản: " + user.getUsername(),
            Map.of("username", user.getUsername())
        );
    }
}