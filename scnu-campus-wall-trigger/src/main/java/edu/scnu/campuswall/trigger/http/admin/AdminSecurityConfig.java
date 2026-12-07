package edu.scnu.campuswall.trigger.http.admin;

import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** 后台请求边界；用户端原有 Bearer 认证继续由入口与领域校验。 */
@Configuration(proxyBeanMethods = false)
@org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication(type = org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type.SERVLET)
public class AdminSecurityConfig {
    @Bean
    AdminLoginLimiter adminLoginLimiter() { return new AdminLoginLimiter(java.time.Clock.systemUTC()); }
    @Bean
    PasswordEncoder adminPasswords() { return new BCryptPasswordEncoder(); }

    @Bean
    UserDetailsService adminDetails(IAdminAccountService accounts) {
        return (String username) -> accounts.findByUsername(username)
                .map((edu.scnu.campuswall.domain.admin.model.entity.AdminAccountEntity account) ->
                        new AdminPrincipal(account.id(), account.username(), account.passwordHash()))
                .orElseThrow(() -> new UsernameNotFoundException("账号或密码错误"));
    }

    @Bean
    @Order(1)
    SecurityFilterChain adminSecurity(HttpSecurity http, AdminLoginLimiter limiter) throws Exception {
        http.securityMatcher("/api/admin/**")
                .addFilterBefore(new AdminLoginThrottleFilter(limiter), org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests((org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rules) -> rules
                        .requestMatchers(HttpMethod.GET, "/api/admin/v1/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/admin/v1/login").permitAll()
                        .requestMatchers("/api/admin/v1/**").hasRole("SUPER_ADMIN")
                        .anyRequest().denyAll())
                .formLogin((org.springframework.security.config.annotation.web.configurers.FormLoginConfigurer<HttpSecurity> form) -> form
                        .loginProcessingUrl("/api/admin/v1/login")
                        .successHandler((jakarta.servlet.http.HttpServletRequest request, HttpServletResponse response,
                                         org.springframework.security.core.Authentication authentication) -> {
                            ((AdminPrincipal) authentication.getPrincipal()).erasePassword();
                            limiter.succeeded(request.getRemoteAddr());
                            request.getSession().setMaxInactiveInterval(8 * 60 * 60);
                            response.setStatus(204);
                        })
                        .failureHandler((jakarta.servlet.http.HttpServletRequest request, HttpServletResponse response,
                                         org.springframework.security.core.AuthenticationException failure) -> {
                            limiter.failed(request.getRemoteAddr());
                            error(response, 401, "账号或密码错误");
                        }))
                .logout((org.springframework.security.config.annotation.web.configurers.LogoutConfigurer<HttpSecurity> logout) -> logout
                        .logoutUrl("/api/admin/v1/logout").invalidateHttpSession(true).deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((jakarta.servlet.http.HttpServletRequest request, HttpServletResponse response,
                                               org.springframework.security.core.Authentication authentication) -> response.setStatus(204)))
                .exceptionHandling((org.springframework.security.config.annotation.web.configurers.ExceptionHandlingConfigurer<HttpSecurity> errors) -> errors
                        .authenticationEntryPoint((jakarta.servlet.http.HttpServletRequest request, HttpServletResponse response,
                                                   org.springframework.security.core.AuthenticationException failure) -> error(response, 401, "请先登录管理员账号"))
                        .accessDeniedHandler((jakarta.servlet.http.HttpServletRequest request, HttpServletResponse response,
                                              org.springframework.security.access.AccessDeniedException failure) -> error(response, 403, "无操作权限或请求校验失败")));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain campusSecurity(HttpSecurity http) throws Exception {
        // 该链不接受管理员会话作为校园身份，现有入口仍完整校验 Bearer 凭证。
        http.securityMatcher("/api/v1/**", "/ws/chat")
                .csrf((org.springframework.security.config.annotation.web.configurers.CsrfConfigurer<HttpSecurity> csrf) -> csrf.disable())
                .sessionManagement((org.springframework.security.config.annotation.web.configurers.SessionManagementConfigurer<HttpSecurity> sessions) ->
                        sessions.sessionCreationPolicy(org.springframework.security.config.http.SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests((org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rules) -> rules.anyRequest().permitAll());
        return http.build();
    }

    @Bean
    @Order(3)
    SecurityFilterChain otherRequests(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests((org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rules) -> rules.anyRequest().denyAll());
        return http.build();
    }

    private static void error(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
