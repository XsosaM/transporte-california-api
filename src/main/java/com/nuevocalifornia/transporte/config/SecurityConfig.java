package com.nuevocalifornia.transporte.config;

import com.nuevocalifornia.transporte.security.ApiKeyFilter;
import com.nuevocalifornia.transporte.security.JwtAuthenticationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    FilterRegistrationBean<ApiKeyFilter> apiKeyFilterServletRegistration(ApiKeyFilter filter) {
        FilterRegistrationBean<ApiKeyFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterServletRegistration(
            JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            ApiKeyFilter apiKeyFilter,
            JwtAuthenticationFilter jwtAuthenticationFilter) {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) ->
                                SecurityErrorWriter.write(
                                        request, response, HttpStatus.UNAUTHORIZED,
                                        "Se requiere autenticación válida"))
                        .accessDeniedHandler((request, response, exception) ->
                                SecurityErrorWriter.write(
                                        request, response, HttpStatus.FORBIDDEN,
                                        "No tienes permiso para realizar esta operación")))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/api/v1/auth/login").permitAll()
                        .requestMatchers(
                                "/api/v1/auth/pasajeros/registro",
                                "/api/v1/auth/pasajeros/login").permitAll()
                        .requestMatchers("/api/v1/salud").permitAll()
                        .requestMatchers("/api/v1/conductor/auth/login").permitAll()
                        .requestMatchers("/api/v1/conductor/**")
                                .hasAnyRole("CONDUCTOR", "ADMINISTRADOR", "DESPACHADOR")
                        .requestMatchers(
                                "/api/v1/rutas/**",
                                "/api/v1/paraderos/**",
                                "/api/v1/paraderos",
                                "/api/v1/alertas",
                                "/api/v1/alertas/**",
                                "/api/v1/unidades/**",
                                "/api/v1/app/**",
                                "/api/v1/telemetria/**",
                                "/api/telemetria/**",
                                "/api/notificaciones/**",
                                "/api/v1/integraciones/django/**").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/v1/admin/asignaciones-diarias")
                                .hasAnyRole("ADMINISTRADOR", "DESPACHADOR")
                        .requestMatchers(
                                "/api/v1/operaciones/iniciar-vuelta",
                                "/api/v1/operaciones/finalizar-vuelta")
                                .hasRole("DESPACHADOR")
                        .requestMatchers("/api/v1/operaciones/marcar-control")
                                .hasRole("INSPECTOR")
                        .requestMatchers("/api/v1/incidencias/reportar")
                                .hasAnyRole("INSPECTOR", "DESPACHADOR")
                        .requestMatchers("/api/v1/operaciones/turnos")
                                .hasAnyRole("ADMINISTRADOR", "DESPACHADOR")
                        .requestMatchers("/api/v1/operaciones/**")
                                .hasAnyRole("ADMINISTRADOR", "DESPACHADOR", "INSPECTOR")
                        .requestMatchers("/api/v1/admin/**", "/api/v1/reportes/**")
                                .hasRole("ADMINISTRADOR")
                        .anyRequest().denyAll())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(apiKeyFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
