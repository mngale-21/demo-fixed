package com.amatuer3.demo.Repository;

import com.amatuer3.demo.model.Subject;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SubjectRepository extends JpaRepository<Subject, Long> {
    List<Subject> findBySchoolCodeAndActiveTrueOrderByNameAsc(String schoolCode);
    Optional<Subject> findBySchoolCodeAndCode(String schoolCode, String code);
}
