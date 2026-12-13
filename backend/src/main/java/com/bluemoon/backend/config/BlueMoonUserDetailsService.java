package com.bluemoon.backend.config;

import com.bluemoon.backend.entity.User;
import com.bluemoon.backend.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BlueMoonUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public BlueMoonUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findWithRoleAndPermissionsByUsernameIgnoreCase(username)
            .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản: " + username));
        return new BlueMoonUserPrincipal(user);
    }
}