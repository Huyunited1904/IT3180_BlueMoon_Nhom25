package com.bluemoon.backend.controller;

import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import com.bluemoon.backend.config.UserSessionRegistry;
import com.bluemoon.backend.dto.ChangePasswordRequest;
import com.bluemoon.backend.dto.CreateUserRequest;
import com.bluemoon.backend.dto.MessageResponse;
import com.bluemoon.backend.dto.UserProfileResponse;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.service.AuthService;
import com.bluemoon.backend.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final AuthService authService;
    private final UserService userService;
    private final UserSessionRegistry userSessionRegistry;

    public UserController(
        AuthService authService,
        UserService userService,
        UserSessionRegistry userSessionRegistry
    ) {
        this.authService = authService;
        this.userService = userService;
        this.userSessionRegistry = userSessionRegistry;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> me(
        @AuthenticationPrincipal BlueMoonUserPrincipal principal
    ) {
        return ResponseEntity.ok(authService.getCurrentUser(principal));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public ResponseEntity<UserProfileResponse> createUser(
        @RequestBody(required = false) CreateUserRequest request
    ) {
        UserProfileResponse created = userService.createUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/me/password")
    public ResponseEntity<MessageResponse> changePassword(
        @AuthenticationPrincipal BlueMoonUserPrincipal principal,
        @RequestBody(required = false) ChangePasswordRequest request,
        HttpServletRequest httpRequest
    ) {
        if (principal == null) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.");
        }

        // Luu DB + ghi audit_logs truoc (commit xong transaction)
        userService.updatePasswordAndAudit(principal.getUserId(), request);

        // Chi thu hoi cac phien khac sau khi DB da commit thanh cong
        HttpSession currentSession = httpRequest.getSession(false);
        String keepSessionId = currentSession == null ? null : currentSession.getId();
        userSessionRegistry.revokeOtherSessions(principal.getUserId(), keepSessionId);

        return ResponseEntity.ok(
            new MessageResponse("Đổi mật khẩu thành công. Các phiên đăng nhập khác đã được đăng xuất.")
        );
    }
}