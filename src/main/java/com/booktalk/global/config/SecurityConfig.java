package com.booktalk.global.config;

import com.booktalk.global.security.JwtAuthenticationFilter;
import com.booktalk.global.security.RestAuthenticationEntryPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 카카오/네이버/구글/페이스북 로그인은 /api/v1/auth/** 에서 처리하고,
 * 그 결과로 발급된 BookTalk 자체 JWT(access token)로 나머지 API를 인증한다.
 * 도서 검색(GET /api/v1/books)은 비로그인 사용자도 둘러볼 수 있게 열어둔다.
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(restAuthenticationEntryPoint))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/books/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/uploads/**").permitAll() // 업로드 이미지 조회는 공개(업로드 POST는 인증 필요)
                        .requestMatchers("/api/v1/admin/spines/**").permitAll() // 책등 재생성 자동화: 컨트롤러의 X-Admin-Token으로 인가
                        .requestMatchers("/api/v1/admin/books/**").permitAll() // 책 정보 일괄 보강·갱신(유지보수): 컨트롤러의 X-Admin-Token으로 인가
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN") // 어드민 웹 API: ADMIN 역할(JWT role 클레임)만
                        .requestMatchers("/ws/**").permitAll() // WebSocket 핸드셰이크 인증은 JwtHandshakeInterceptor에서 처리
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
