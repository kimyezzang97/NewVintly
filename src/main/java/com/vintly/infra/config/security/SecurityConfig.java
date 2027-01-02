package com.vintly.infra.config.security;

import com.vintly.interfaces.filter.jwt.CustomLogoutFilter;
import com.vintly.interfaces.filter.jwt.JWTFilter;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.interfaces.filter.jwt.LoginFilter;
import com.vintly.domain.member.repo.MemberRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfException;
import java.util.Arrays;
import java.util.List;

@Configuration // Configuration 등록하기
@EnableWebSecurity // 스프링 시큐리티 필터가 스프링 필터체인에 등록이 된다.
public class SecurityConfig {

    private final AuthenticationConfiguration authenticationConfiguration;
    private final JWTUtil jwtUtil;
    private final MemberRepository memberRepository;
    private final StringRedisTemplate redisTemplate;
    private final List<String> allowedOrigins;

    public SecurityConfig(AuthenticationConfiguration authenticationConfiguration, JWTUtil jwtUtil,
                          MemberRepository memberRepository, StringRedisTemplate redisTemplate,
                          @Value("${cors.allowed-origins:http://localhost:3000,http://localhost:8080}") List<String> allowedOrigins) {
        this.authenticationConfiguration = authenticationConfiguration;
        this.jwtUtil = jwtUtil;
        this.memberRepository = memberRepository;
        this.redisTemplate = redisTemplate;
        this.allowedOrigins = allowedOrigins.stream()
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
    }

    /**
     * [관리자 웹 체인] /admin/** 전용 — 세션 + Form 로그인 + CSRF 보호.
     * 기존 모바일/API용 JWT Stateless 체인(@Order(2))과 완전히 분리해 서로 영향을 주지 않는다.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain adminFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/admin", "/admin/**")
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/admin/login", "/admin/css/**", "/admin/js/**", "/admin/img/**").permitAll()
                        .anyRequest().hasRole("ADMIN"))
                .formLogin(form -> form
                        .loginPage("/admin/login")
                        .loginProcessingUrl("/admin/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/admin", true)
                        .failureUrl("/admin/login?error=true")
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/admin/logout")
                        .logoutSuccessUrl("/admin/login?logout=true")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID"))
                .exceptionHandling(ex -> ex
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            // CSRF 위반은 403 반환, 권한 부족(ROLE_USER)은 세션을 정리하고 로그인 화면으로 안내
                            if (accessDeniedException instanceof CsrfException) {
                                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid CSRF token");
                                return;
                            }
                            HttpSession session = request.getSession(false);
                            if (session != null) {
                                session.invalidate();
                            }
                            SecurityContextHolder.clearContext();
                            response.sendRedirect("/admin/login?denied=true");
                        }));

        return http.build();
    }

    /**
     * [API 체인] 기존 모바일/클라이언트용 JWT Stateless 필터체인.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception{

        http
                // csrf : 주로 SSR인 경우 필요(html 코드를 수정하기 때문이라고 함), API 이기에 disable-
                .csrf(AbstractHttpConfigurer::disable)

                // form 로그인 방식 미사용으로 disable
                .formLogin(AbstractHttpConfigurer::disable)

                // http 인증방식 미사용으로 disable
                .httpBasic(AbstractHttpConfigurer::disable)

                // 경로 인증 인가 설정
                .authorizeHttpRequests(
                        (auth) -> auth
                                // 인증 없이 허용
                                .requestMatchers("/login", "/logout").permitAll()
                                .requestMatchers("/api/v1/members/nickname/**", "/api/v1/members/email/**", "/api/v1/members/join").permitAll()
                                .requestMatchers("/api/v1/auth/**").permitAll()
                                .requestMatchers("/members/verify/**").permitAll()
                                // 개인화 피드 조회는 인증 필수 (/api/v1/feeds/{id} 보다 먼저 매칭)
                                .requestMatchers(HttpMethod.GET, "/api/v1/feeds/following").authenticated()
                                // 공개 조회 API (웹/SEO 비로그인 열람 허용, CUD 및 개인화 API는 인증 필수 유지)
                                .requestMatchers(HttpMethod.GET,
                                        "/api/v1/genres",
                                        "/api/v1/vintages",
                                        "/api/v1/vintages/search",
                                        "/api/v1/vintages/{id}",
                                        "/api/v1/boards",
                                        "/api/v1/boards/{id}",
                                        "/api/v1/feeds",
                                        "/api/v1/feeds/{id}",
                                        "/api/v1/users/search",
                                        "/api/v1/users/{id}",
                                        "/api/v1/users/{id}/feeds",
                                        "/api/v1/users/{id}/followers",
                                        "/api/v1/users/{id}/following",
                                        "/api/v1/youtube-links").permitAll()
                                .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                                .requestMatchers("/actuator/health", "/actuator/prometheus").permitAll()
                                .requestMatchers("/", "/favicon.ico", "/robots.txt").permitAll()
                                // /error forward는 JWTFilter가 재실행되지 않아, 막으면 실제 에러가 401로 덮어써짐
                                .requestMatchers("/error").permitAll()
                                // ADMIN 전용
                                .requestMatchers("/admin").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.POST, "/api/v1/vintages").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.PATCH, "/api/v1/vintages/{id}").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.DELETE, "/api/v1/vintages/{id}").hasRole("ADMIN")
                                // 나머지는 인증 필수
                                .anyRequest().authenticated()
                )

                // 인증/인가 예외 처리
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType("application/json;charset=UTF-8");
                            response.getWriter().write("{\"success\":false,\"code\":401,\"msg\":\"로그인이 필요합니다.\",\"data\":null}");
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType("application/json;charset=UTF-8");
                            response.getWriter().write("{\"success\":false,\"code\":403,\"msg\":\"접근 권한이 없습니다.\",\"data\":null}");
                        })
                )

                // 세션 없이 (stateless) / JWT 사용
                .sessionManagement((sessionManagement) -> sessionManagement
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                /** JWT 설정 **/
                .addFilterBefore(new JWTFilter(jwtUtil, redisTemplate), LoginFilter.class)

                .addFilterAt(new LoginFilter(authenticationManager(authenticationConfiguration), jwtUtil, memberRepository, redisTemplate), UsernamePasswordAuthenticationFilter.class)

                .addFilterBefore(new CustomLogoutFilter(jwtUtil, redisTemplate), LogoutFilter.class)
                .cors(cors -> cors.configurationSource(corsConfigurationSource())); // 최신 방식으로 CORS 설정
        return http.build();
    }

    // 비밀번호 암호화
    @Bean
    BCryptPasswordEncoder bCryptPasswordEncoder(){
        return new BCryptPasswordEncoder();
    }

    // AuthenticationManager 반환 Bean
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {

        return configuration.getAuthenticationManager();
    }

    @Bean
    @ConditionalOnProperty(name = "spring.h2.console.enabled",havingValue = "true")
    public WebSecurityCustomizer configureH2ConsoleEnable() {
        return web -> web.ignoring()
                .requestMatchers(PathRequest.toH2Console());
    }

    // CORS 설정 (와일드카드 '*' 금지 — 신뢰 Origin 화이트리스트만 허용)
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration corsConfiguration = new CorsConfiguration();
        corsConfiguration.setAllowedOriginPatterns(allowedOrigins);
        corsConfiguration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        corsConfiguration.setAllowedHeaders(Arrays.asList("*"));
        corsConfiguration.setExposedHeaders(Arrays.asList("access", "Cache-Control", "Content-Type"));
        corsConfiguration.setAllowCredentials(true); // 쿠키 인증 허용
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", corsConfiguration);
        return source;
    }
}
