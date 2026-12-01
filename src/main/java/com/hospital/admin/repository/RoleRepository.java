package com.hospital.admin.repository;

import com.hospital.admin.entity.Role;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByCodeAndEnabledTrue(String code);

    @EntityGraph(attributePaths = "permissions")
    List<Role> findAllByCodeInAndEnabledTrue(Collection<String> codes);
}