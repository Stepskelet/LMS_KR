package ru.mirea.lms;

import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {
    @Bean
    SecurityFilterChain web(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/register", "/style.css", "/art/**", "/error").permitAll()
                .requestMatchers("/teach/**").hasRole("TEACHER")
                .requestMatchers("/study/**").hasRole("STUDENT")
                .anyRequest().authenticated())
            .formLogin(login -> login.loginPage("/login").defaultSuccessUrl("/", true))
            .logout(logout -> logout.logoutSuccessUrl("/login"))
            .build();
    }

    @Bean
    PasswordEncoder encoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService users(Accounts accounts) {
        return email -> {
            Account a = accounts.findByEmail(email.strip().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("Нет пользователя"));
            return User.withUsername(a.email).password(a.passwordHash).roles(a.role).build();
        };
    }

    @Bean
    @org.springframework.core.annotation.Order(1)
    ApplicationRunner demo(Accounts accounts, PasswordEncoder encoder,
                           @Value("${TEACHER_PASSWORD}") String password) {
        return args -> {
            if (accounts.findByEmail("teacher@lms.local").isEmpty()) {
                Account teacher = new Account();
                teacher.email = "teacher@lms.local";
                teacher.name = "Преподаватель";
                teacher.role = "TEACHER";
                teacher.passwordHash = encoder.encode(password);
                accounts.save(teacher);
            }
        };
    }
}
