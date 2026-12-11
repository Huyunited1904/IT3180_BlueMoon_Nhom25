package com.bluemoon.backend.repository;

import com.bluemoon.backend.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    @Query("""
        SELECT DISTINCT u FROM User u
        JOIN FETCH u.role r
        LEFT JOIN FETCH r.permissions
        WHERE LOWER(u.username) = LOWER(:username)
        """)
    Optional<User> findWithRoleAndPermissionsByUsernameIgnoreCase(@Param("username") String username);

    @Query("""
        SELECT DISTINCT u FROM User u
        JOIN FETCH u.role r
        LEFT JOIN FETCH r.permissions
        WHERE u.id = :id
        """)
    Optional<User> findWithRoleAndPermissionsById(@Param("id") Long id);

    boolean existsByUsernameIgnoreCase(String username);
}