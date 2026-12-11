package com.bluemoon.backend.config;

import com.bluemoon.backend.entity.Permission;
import com.bluemoon.backend.entity.User;
import com.bluemoon.backend.entity.UserStatus;
import java.io.Serial;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class BlueMoonUserPrincipal implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long userId;
    private final String username;
    private final String passwordHash;
    private final String fullName;
    private final String phone;
    private final String roleCode;
    private final List<String> permissions;
    private final boolean active;
    private final List<GrantedAuthority> authorities;

    public BlueMoonUserPrincipal(User user) {
        this.userId = user.getId();
        this.username = user.getUsername();
        this.passwordHash = user.getPasswordHash();
        this.fullName = user.getFullName();
        this.phone = user.getPhone();
        this.roleCode = user.getRole().getCode();
        this.active = user.getStatus() == UserStatus.ACTIVE;

        List<String> permCodes = user.getRole().getPermissions().stream()
            .map(Permission::getCode)
            .sorted(Comparator.naturalOrder())
            .toList();
        this.permissions = Collections.unmodifiableList(permCodes);

        List<GrantedAuthority> authList = new ArrayList<>();
        authList.add(new SimpleGrantedAuthority("ROLE_" + this.roleCode));
        for (String permCode : permCodes) {
            authList.add(new SimpleGrantedAuthority(permCode));
        }
        this.authorities = Collections.unmodifiableList(authList);
    }

    public Long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getRoleCode() {
        return roleCode;
    }

    public List<String> getPermissions() {
        return permissions;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return active;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof BlueMoonUserPrincipal that)) {
            return false;
        }
        return Objects.equals(userId, that.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId);
    }
}