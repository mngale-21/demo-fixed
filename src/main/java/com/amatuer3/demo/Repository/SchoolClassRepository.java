package com.amatuer3.demo.Repository;

import com.amatuer3.demo.model.SchoolClass;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SchoolClassRepository extends JpaRepository<SchoolClass, Long> {
    List<SchoolClass> findBySchoolCodeAndActiveTrueOrderByNameAsc(String schoolCode);
    Optional<SchoolClass> findBySchoolCodeAndName(String schoolCode, String name);
    Optional<SchoolClass> findBySchoolCodeAndTeacherUsernameAndActiveTrue(String schoolCode, String teacherUsername);
    List<SchoolClass> findBySchoolCodeAndTeacherUsername(String schoolCode, String teacherUsername);
}
