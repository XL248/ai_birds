package com.eco.bird.security;

import com.eco.bird.auth.application.AuthException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class CurrentUserProvider {
    public RbacPrincipal require(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof RbacPrincipal principal)) {
            throw new AuthException(
                    HttpStatus.UNAUTHORIZED,
                    "UNAUTHENTICATED",
                    "请先登录");
        }
        return principal;
    }

    public Integer requireUserId(Authentication authentication) {
        return require(authentication).userId();
    }
}
