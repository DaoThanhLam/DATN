package com.vn.financemanage.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import com.vn.financemanage.repository.UserRepository;

@Configuration
public class SecurityConfig {

    private final CustomLoginSuccessHandler customLoginSuccessHandler;
    private final UserRepository userRepository;

    public SecurityConfig(
            CustomLoginSuccessHandler customLoginSuccessHandler,
            UserRepository userRepository
    ) {
        this.customLoginSuccessHandler = customLoginSuccessHandler;
        this.userRepository = userRepository;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {

        http
            .authorizeHttpRequests(auth -> auth
                // Các trang được phép truy cập khi chưa đăng nhập
                .requestMatchers(
                    "/login",
                    "/register",
                    "/verify-register-otp",
                    "/verify-register-otp/**",
                    "/forgot-password",
                    "/reset-password",
                    "/css/**",
                    "/js/**",
                    "/images/**",
                    "/uploads/**"
                ).permitAll()

                // Chỉ ADMIN được truy cập trang quản trị
                .requestMatchers("/admin/**")
                .hasRole("ADMIN")

                // Các trang còn lại yêu cầu đăng nhập
                .anyRequest().authenticated()
            )

            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .successHandler(customLoginSuccessHandler)
               .failureHandler((request, response, exception) -> {

                    String email = request.getParameter("username");

                    boolean isLocked = userRepository.findByEmail(email)
                            .map(user -> "LOCKED".equalsIgnoreCase(user.getStatus()))
                            .orElse(false);

                    if (isLocked) {
                        response.sendRedirect("/login?locked=true");
                    } else {
                        response.sendRedirect("/login?error=true");
                    }
                })
                .permitAll()
            )

            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout=true")
                .permitAll()
            );

        return http.build();
    }
}
