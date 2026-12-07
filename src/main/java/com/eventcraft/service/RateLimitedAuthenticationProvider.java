package com.eventcraft.service;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class RateLimitedAuthenticationProvider implements AuthenticationProvider {

    private final DaoAuthenticationProvider delegate;
    private final LoginAttemptService attempts;

    public RateLimitedAuthenticationProvider(UserDetailsService users, PasswordEncoder passwordEncoder,
                                             LoginAttemptService attempts) {
        this.delegate = new DaoAuthenticationProvider(passwordEncoder);
        this.delegate.setUserDetailsService(users);
        this.attempts = attempts;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String username = authentication.getName();
        if (attempts.isBlocked(username)) {
            throw new LockedException("Terlalu banyak percobaan masuk. Coba lagi dalam 15 menit.");
        }
        try {
            Authentication result = delegate.authenticate(authentication);
            attempts.recordSuccess(username);
            return result;
        } catch (BadCredentialsException exception) {
            attempts.recordFailure(username);
            throw exception;
        }
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
