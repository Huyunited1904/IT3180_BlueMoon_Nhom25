package com.bluemoon.backend.service;

import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import com.bluemoon.backend.config.UserSessionRegistry;
import com.bluemoon.backend.dto.LoginRequest;
import com.bluemoon.backend.dto.LoginResponse;
import com.bluemoon.backend.dto.MessageResponse;
import com.bluemoon.backend.dto.UserProfileResponse;
import com.bluemoon.backend.entity.Permission;
import com.bluemoon.backend.entity.User;
import com.bluemoon.backend.entity.UserStatus;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;
    private final UserSessionRegistry userSessionRegistry;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        SecurityContextRepository securityContextRepository,
        CsrfTokenRepository csrfTokenRepository,
        UserSessionRegistry userSessionRegistry
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
        this.userSessionRegistry = userSessionRegistry;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(
        LoginRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        String rawUsername = request == null ? null : request.username();
        String rawPassword = request == null ? null : request.password();

        if (rawUsername == null || rawUsername.isBlank()) {
            fieldErrors.put("username", "Tên đăng nhập không được để trống.");
        }
        if (rawPassword == null || rawPassword.isEmpty()) {
            fieldErrors.put("password", "Mật khẩu không được để trống.");
        }
        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin đăng nhập.", fieldErrors);
        }

        User user = userRepository.findWithRoleAndPermissionsByUsernameIgnoreCase(rawUsername.trim())
            .orElseThrow(() -> ApiException.unauthorized(
                "INVALID_CREDENTIALS",
                "Tên đăng nhập hoặc mật khẩu không đúng."
            ));

        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw ApiException.unauthorized(
                "INVALID_CREDENTIALS",
                "Tên đăng nhập hoặc mật khẩu không đúng."
            );
        }

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw ApiException.forbidden(
                "ACCOUNT_LOCKED",
                "Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên."
            );
        }

        HttpSession existingSession = httpRequest.getSession(false);
        HttpSession session;
        if (existingSession != null) {
            userSessionRegistry.unregisterSession(existingSession.getId());
            httpRequest.changeSessionId();
            session = httpRequest.getSession(false);
        } else {
            session = httpRequest.getSession(true);
        }

        BlueMoonUserPrincipal principal = new BlueMoonUserPrincipal(user);
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
            principal,
            null,
            principal.getAuthorities()
        );

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        userSessionRegistry.registerSession(user.getId(), session);
        rotateCsrfToken(httpRequest, httpResponse);

        return new LoginResponse(toUserProfile(user));
    }

    public MessageResponse logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            userSessionRegistry.unregisterSession(session.getId());
            try {
                session.invalidate();
            } catch (IllegalStateException ignored) {
                // Phien da het han truoc do
            }
        }

        SecurityContextHolder.clearContext();

        ResponseCookie clearSessionCookie = ResponseCookie.from("JSESSIONID", "")
            .httpOnly(true)
            .sameSite("Lax")
            .path("/")
            .maxAge(0)
            .build();
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, clearSessionCookie.toString());

        rotateCsrfToken(httpRequest, httpResponse);

        return new MessageResponse("Đăng xuất thành công.");
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUser(BlueMoonUserPrincipal principal) {
        if (principal == null) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.");
        }

        User user = userRepository.findWithRoleAndPermissionsById(principal.getUserId())
            .filter(u -> u.getStatus() == UserStatus.ACTIVE)
            .orElseThrow(() -> ApiException.unauthorized(
                "UNAUTHENTICATED",
                "Phiên đăng nhập không hợp lệ hoặc tài khoản không còn hoạt động."
            ));

        return toUserProfile(user);
    }

    public static UserProfileResponse toUserProfile(User user) {
        List<String> permissions = user.getRole().getPermissions().stream()
            .map(Permission::getCode)
            .sorted(Comparator.naturalOrder())
            .toList();

        return new UserProfileResponse(
            user.getId(),
            user.getUsername(),
            user.getFullName(),
            user.getPhone(),
            user.getRole().getCode(),
            permissions
        );
    }

    private void rotateCsrfToken(HttpServletRequest request, HttpServletResponse response) {
        CsrfToken newToken = csrfTokenRepository.generateToken(request);
        csrfTokenRepository.saveToken(newToken, request, response);
    }
}