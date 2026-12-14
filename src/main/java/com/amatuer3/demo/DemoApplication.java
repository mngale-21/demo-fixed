package com.amatuer3.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.amatuer3.demo.Repository.UserRepository;
import com.amatuer3.demo.model.User;


@SpringBootApplication
public class DemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }

    /** Creates one admin only when explicitly configured for an empty database. */
    @Bean
    CommandLineRunner bootstrapAdmin(UserRepository users, PasswordEncoder encoder,
                                     @Value("${INITIAL_ADMIN_USERNAME:}") String username,
                                     @Value("${INITIAL_ADMIN_PASSWORD:}") String password,
                                     @Value("${INITIAL_ADMIN_EMAIL:}") String email,
                                     @Value("${INITIAL_STUDENT_USERNAME:}") String studentUsername,
                                     @Value("${INITIAL_STUDENT_PASSWORD:}") String studentPassword) {
        return args -> {
            if (username != null && !username.isBlank() && password != null && password.length() >= 8
                    && users.findByUsername(username.trim()).isEmpty()) {
                User admin = new User();
                admin.setUsername(username.trim()); admin.setFirstName("System");
                admin.setMiddleName("Administrator"); admin.setLastName("Account");
                admin.setRole("ADMIN"); admin.setSchoolCode("DEFAULT");
                admin.setEmail(email == null || email.isBlank() ? null : email.trim().toLowerCase());
                admin.setPassword(encoder.encode(password));
                users.save(admin);
            }
            if (studentUsername != null && !studentUsername.isBlank() && studentPassword != null
                    && studentPassword.length() >= 8 && users.findByUsername(studentUsername.trim()).isEmpty()) {
                User student = new User();
                student.setUsername(studentUsername.trim()); student.setFirstName("Demo");
                student.setMiddleName("Student"); student.setLastName("Account");
                student.setRole("STUDENT"); student.setSchoolCode("DEFAULT");
                student.setPassword(encoder.encode(studentPassword));
                users.save(student);
            }
        };
    }

}
