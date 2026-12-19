package com.office.supplies.web.security;

/* REST flow: Настраивает Security до REST-контроллеров: публичные и защищённые маршруты, роли и подключение JWT-фильтра. */

import com.office.supplies.web.auth.AuthProperties;
import com.office.supplies.web.auth.JwtService;
import com.office.supplies.web.mobile.AuditService;
import com.office.supplies.web.mobile.AuditTrailFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.time.Clock;

@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(AuthProperties.class)
public class SecurityConfiguration {

    @Bean
    public JwtService jwtService(AuthProperties properties, Clock clock) {
        return new JwtService(properties.getJwtSecret(), properties.getAccessTokenTtl(), clock);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public UserDetailsService emptyUserDetailsService() {
        return new InMemoryUserDetailsManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService,
                                                   AuditService auditService) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/", "/error", "/index.html", "/favicon.ico", "/static/**").permitAll()
                        .requestMatchers("/api/auth/login", "/api/auth/refresh", "/api/auth/logout").permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**",
                                "/actuator/health").permitAll()
                        .requestMatchers("/api/auth/accounts", "/api/admin/**",
                                "/api/users/**", "/api/audit/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/requests/*/final").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/export/**")
                        .hasAnyRole("EDITOR", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/employees/**", "/api/requests/**",
                                "/api/statistics/**").hasAnyRole("VIEWER", "EDITOR", "ADMIN")
                        .requestMatchers("/api/employees/**", "/api/requests/**")
                        .hasAnyRole("EDITOR", "ADMIN")
                        .requestMatchers("/api/auth/me", "/api/auth/change-password").authenticated()
                        .requestMatchers("/api/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .addFilterBefore(new JwtAuthenticationFilter(jwtService),
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new AuditTrailFilter(auditService),
                        JwtAuthenticationFilter.class);
        return http.build();
    }
}
