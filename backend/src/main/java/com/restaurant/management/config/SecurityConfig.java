package com.restaurant.management.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CustomUserDetailsService userDetailsService;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::disable)) // for H2 console
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                // Answer here: the default forwards to /error, which has no signed-in user and turns 403 into 401
                .accessDeniedHandler((request, response, denied) -> {
                    response.setStatus(HttpStatus.FORBIDDEN.value());
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"message\":\"Tài khoản của bạn không có quyền làm việc này\"}");
                }))
            .authorizeHttpRequests(auth -> auth
                // Public authentication & Swagger & H2
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/h2-console/**").permitAll()

                // Public Menu & Category viewing
                .requestMatchers(HttpMethod.GET, "/api/menu/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/categories/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/tables/**").permitAll()

                // Public Table Reservations & Customer Ordering
                .requestMatchers(HttpMethod.POST, "/api/reservations").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/reservations/lookup").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/orders/customer").permitAll()

                // Staff + Admin Workspace operations (POS, Table status, Reservations, Quick stock toggle)
                .requestMatchers(HttpMethod.GET, "/api/reservations", "/api/reservations/*").hasAnyAuthority("ROLE_STAFF", "ROLE_ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/reservations/*/status").hasAnyAuthority("ROLE_STAFF", "ROLE_ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/tables/*/status").hasAnyAuthority("ROLE_STAFF", "ROLE_ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/menu/*/toggle-availability").hasAnyAuthority("ROLE_STAFF", "ROLE_ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/orders/table/*/active", "/api/orders/*").hasAnyAuthority("ROLE_STAFF", "ROLE_ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/orders", "/api/orders/*/items", "/api/orders/*/checkout", "/api/orders/*/move", "/api/orders/items/*/cancel").hasAnyAuthority("ROLE_STAFF", "ROLE_ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/orders/*/status").hasAnyAuthority("ROLE_STAFF", "ROLE_ADMIN")

                // Kitchen screen and dish progress: kitchen, staff and admin
                .requestMatchers("/api/kitchen/**").hasAnyAuthority("ROLE_KITCHEN", "ROLE_STAFF", "ROLE_ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/orders/items/*/status").hasAnyAuthority("ROLE_KITCHEN", "ROLE_STAFF", "ROLE_ADMIN")

                // Admin-only management & analytics endpoints
                .requestMatchers("/api/**").hasAuthority("ROLE_ADMIN")
                .anyRequest().authenticated()
            );

        http.authenticationProvider(authenticationProvider());
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("*"));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList("Authorization", "Content-Type", "X-Requested-With", "Accept"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
