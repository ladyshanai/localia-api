package com.localia.api.user.repository;

import com.localia.api.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByGoogleSubject(String googleSubject);

    Optional<User> findByEmailIgnoreCase(String email);
}
