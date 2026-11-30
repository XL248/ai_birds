package com.eco.bird.security;

import com.eco.bird.rbac.application.RbacAuthorizationCache;
import com.eco.bird.rbac.domain.EffectiveAuthorization;
import com.eco.bird.auth.application.JwtTokenService;
import com.eco.bird.auth.domain.AccessTokenClaims;
import com.eco.bird.auth.infrastructure.persistence.AuthSessionMapper;
import com.eco.bird.mapper.UserMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RbacAuthenticationFilter extends OncePerRequestFilter {
    private final RbacAuthorizationCache authorizationCache;
    private final JwtTokenService jwtTokenService;
    private final AuthSessionMapper sessionMapper;
    private final UserMapper userMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorizationHeader != null
                && authorizationHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
            try {
                AccessTokenClaims claims = jwtTokenService.validateAccessToken(
                        authorizationHeader.substring(7).strip());
                if (sessionMapper.isActive(claims.sessionId(), claims.userId()) == 0
                        || userMapper.countActiveById(claims.userId()) == 0) {
                    SecurityContextHolder.clearContext();
                    filterChain.doFilter(request, response);
                    return;
                }
                EffectiveAuthorization effectiveAuthorization =
                        authorizationCache.load(claims.userId());
                List<SimpleGrantedAuthority> authorities = new ArrayList<>();
                effectiveAuthorization.roles().stream()
                        .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .forEach(authorities::add);
                effectiveAuthorization.permissions().stream()
                        .map(SimpleGrantedAuthority::new)
                        .forEach(authorities::add);

                RbacPrincipal principal = new RbacPrincipal(
                        claims.userId(),
                        claims.username(),
                        claims.sessionId(),
                        effectiveAuthorization.roles(),
                        effectiveAuthorization.permissions());
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(principal, null, authorities);
                authentication.setDetails(
                        new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
            } catch (RuntimeException exception) {
                log.debug("JWT authentication skipped: {}", exception.getMessage());
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
