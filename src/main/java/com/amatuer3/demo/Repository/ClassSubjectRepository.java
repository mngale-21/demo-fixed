package com.amatuer3.demo.Repository;

import com.amatuer3.demo.model.ClassSubject;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ClassSubjectRepository extends JpaRepository<ClassSubject, Long> {
    List<ClassSubject> findBySchoolCodeAndClassNameAndActiveTrueOrderBySubjectCodeAsc(String schoolCode, String className);
    List<ClassSubject> findBySchoolCodeAndClassNameOrderBySubjectCodeAsc(String schoolCode, String className);
    List<ClassSubject> findBySchoolCodeAndActiveTrueOrderByClassNameAscSubjectCodeAsc(String schoolCode);
    Optional<ClassSubject> findBySchoolCodeAndClassNameAndSubjectCode(String schoolCode, String className, String subjectCode);
}
