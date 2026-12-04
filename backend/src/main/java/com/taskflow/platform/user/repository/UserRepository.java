package com.taskflow.platform.user.repository;

import com.taskflow.platform.user.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    @Query("select distinct u from User u where u.username = :username")
    Optional<User> findWithRolesByUsername(@Param("username") String username);

    @EntityGraph(attributePaths = {"roles"})
    @Query("select distinct u from User u where u.id = :id")
    Optional<User> findWithRolesById(@Param("id") Long id);

    boolean existsByUsername(String username);

    List<User> findAllByStatusOrderByRealNameAsc(Integer status);

    long countByStatus(Integer status);

    @Query("select count(distinct u) from User u join u.roles r where r.code = 'ADMIN' and u.status = 1")
    long countActiveAdmins();
}
