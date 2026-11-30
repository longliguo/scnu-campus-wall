package edu.scnu.campuswall.trigger.http.admin;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.time.Instant;

/** 只限制登录尝试，不承担接口权限判断。 */
final class AdminLoginThrottleFilter extends OncePerRequestFilter {
    private final AdminLoginLimiter limiter;
    AdminLoginThrottleFilter(AdminLoginLimiter limiter) { this.limiter = limiter; }
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !"/api/admin/v1/login".equals(request.getServletPath());
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (limiter.blocked(request.getRemoteAddr(), Instant.now())) {
            response.setStatus(429);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"message\":\"登录失败次数过多，请十五分钟后重试\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
