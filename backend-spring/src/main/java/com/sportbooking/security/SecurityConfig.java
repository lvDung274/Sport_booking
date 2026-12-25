package com.sportbooking.security;

import com.sportbooking.dto.MessageResponse;
import com.sportbooking.entity.enums.Role;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class SecurityConfig {

    /** Endpoints that need no token. A stale token sent to them is ignored. */
    private static final RequestMatcher PUBLIC = publicEndpoints();

    private static RequestMatcher publicEndpoints() {
        PathPatternRequestMatcher.Builder path = PathPatternRequestMatcher.withDefaults();
        List<RequestMatcher> matchers = new ArrayList<>();
        for (String url : List.of("/api/v1/auth/register", "/api/v1/auth/login")) {
            matchers.add(path.matcher(HttpMethod.POST, url));
        }
        for (String url : List.of("/uploads/courts/**", "/api/v1/time-slots", "/api/v1/courts/search",
                "/api/v1/courts/*/details", "/api/v1/courts/*/availability", "/api/v1/courts/*/time-slots",
                "/api/v1/courts/*/schedules", "/api/v1/courts/*/prices", "/api/v1/courts/*/reviews",
                "/api/v1/payments/online/availability", "/api/v1/payments/vnpay/availability",
                "/api/v1/payments/vnpay/ipn")) {
            matchers.add(path.matcher(HttpMethod.GET, url));
        }
        // the web pages served from classpath:/static
        for (String url : List.of("/", "/*.html", "/css/**", "/js/**", "/favicon.ico")) {
            matchers.add(path.matcher(HttpMethod.GET, url));
        }
        return new OrRequestMatcher(matchers);
    }

    private final ObjectMapper objectMapper;

    public SecurityConfig(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, ex) -> write(response, 401,
                request.getHeader(HttpHeaders.AUTHORIZATION) == null ? "Chưa đăng nhập" : "Token không hợp lệ");
        AccessDeniedHandler forbidden = (request, response, ex) -> write(response, 403, "Không có quyền truy cập");

        DefaultBearerTokenResolver defaultResolver = new DefaultBearerTokenResolver();
        BearerTokenResolver resolver = request -> PUBLIC.matches(request) ? null : defaultResolver.resolve(request);

        String owner = Role.OWNER.getValue();

        return http
                .csrf(csrf -> csrf.disable()) // stateless API, token sent in a header
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC).permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/v1/auth/admin").hasAuthority(Role.ADMIN.getValue())
                        .requestMatchers("/api/v1/owner/**", "/api/v1/schedules/**", "/api/v1/prices/**")
                        .hasAuthority(owner)
                        .requestMatchers(HttpMethod.GET, "/api/v1/courts").hasAuthority(owner)
                        .requestMatchers(HttpMethod.POST, "/api/v1/courts", "/api/v1/courts/*/time-slots/**")
                        .hasAuthority(owner)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/courts/*").hasAuthority(owner)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/courts/*", "/api/v1/courts/*/time-slots/**")
                        .hasAuthority(owner)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenResolver(resolver)
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter())))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .build();
    }

    /** The "role" claim becomes the authority, e.g. hasAuthority("ChuSan"). */
    private JwtAuthenticationConverter roleConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String role = jwt.getClaimAsString("role");
            return role == null ? List.of() : List.of(new SimpleGrantedAuthority(role));
        });
        return converter;
    }

    private void write(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(new MessageResponse(message)));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("*"));
        config.setAllowedMethods(List.of("*"));
        config.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
