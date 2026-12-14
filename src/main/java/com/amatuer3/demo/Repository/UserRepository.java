package com.amatuer3.demo.Repository;

import com.amatuer3.demo.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findByEmail(String email); // Ongeza hii
    Optional<User> findByResetToken(String resetToken); // Ongeza hii
    List<User> findBySchoolCodeAndRoleOrderByFirstNameAsc(String schoolCode, String role);
    List<User> findBySchoolCodeAndClassNameAndRoleOrderByFirstNameAsc(String schoolCode, String className, String role);
}
