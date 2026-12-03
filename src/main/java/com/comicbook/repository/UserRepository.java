package com.comicbook.repository;

import com.comicbook.model.User;
import com.comicbook.model.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByPhone(String phone);
    boolean existsByEmailIgnoreCase(String email);
    List<User> findAllByOrderByCreatedAtDesc();
    long countByRole(UserRole role);
}
