package com.eventhive.eventhive.repository;

import com.eventhive.eventhive.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByRoleRefNameIgnoreCaseOrderByIdDesc(String roleName);

    long countByRoleRefNameIgnoreCase(String roleName);

    long countByRoleRefNameIgnoreCaseAndActiveTrue(String roleName);
}
