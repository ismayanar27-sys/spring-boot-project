package com.myapp.myapp.configs;

import com.myapp.myapp.models.User;
import com.myapp.myapp.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// tətbiq başlayanda ilk admini env dəyişənlərindən yaradır
// (əl ilə SQL və BCrypt hash lazım olmasın)
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder; // SecurityConfig-dəki BCrypt bean

    @Value("${admin.username:}")
    private String username;

    @Value("${admin.password:}")
    private String password;

    @Override
    public void run(String... args) {

        // env dəyişənləri təyin olunmayıbsa heç nə etmir (mövcud admin pozulmur)
        if (username.isBlank() || password.isBlank()) {
            log.info("ADMIN_USERNAME/ADMIN_PASSWORD təyin olunmayıb, admin yaradılmadı.");
            return;
        }

        // istifadəçi artıq varsa üzərinə yazmır (parol dəyişməz)
        if (userRepository.findByUsername(username).isPresent()) {
            log.info("Admin artıq mövcuddur: {}", username);
            return;
        }

        User admin = new User();
        admin.setUsername(username);
        admin.setPassword(passwordEncoder.encode(password)); // BCrypt ilə hash
        admin.setRole("ADMIN");
        userRepository.save(admin);

        log.info("İlk admin istifadəçisi yaradıldı: {}", username);
    }
}