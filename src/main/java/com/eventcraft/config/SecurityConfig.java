package com.eventcraft.config;

import com.eventcraft.service.AppUserDetailsService;
import com.eventcraft.service.RateLimitedAuthenticationProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AppUserDetailsService users,
            RateLimitedAuthenticationProvider authenticationProvider, Environment environment,
            @Value("${eventcraft.security.remember-me-key}") String rememberMeKey) throws Exception {
        validateRememberMeKey(rememberMeKey, environment.acceptsProfiles(Profiles.of("prod")));
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/register", "/css/**", "/js/**", "/error", "/actuator/health").permitAll()
                .anyRequest().authenticated())
            .authenticationProvider(authenticationProvider)
            .formLogin(form -> form.loginPage("/login").usernameParameter("email")
                .defaultSuccessUrl("/", true).failureUrl("/login?error").permitAll())
            .rememberMe(remember -> remember.key(rememberMeKey).tokenValiditySeconds(7 * 24 * 60 * 60)
                .userDetailsService(users))
            .logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true).deleteCookies("JSESSIONID", "remember-me"))
            .exceptionHandling(exceptions -> exceptions.accessDeniedHandler((request, response, denied) ->
                    response.sendError(org.springframework.http.HttpStatus.FORBIDDEN.value())))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; base-uri 'self'; form-action 'self'; "
                                + "frame-ancestors 'none'; object-src 'none'; script-src 'self'; "
                                + "style-src 'self'; img-src 'self' data:"))
                .frameOptions(frame -> frame.deny())
                .referrerPolicy(referrer -> referrer.policy(
                        ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)));
        return http.build();
    }

    static void validateRememberMeKey(String key, boolean production) {
        if (production && (key == null || key.isBlank() || key.length() < 32
                || "development-only-change-this-key".equals(key))) {
            throw new IllegalStateException("REMEMBER_ME_KEY wajib berisi minimal 32 karakter di profil prod.");
        }
    }
}
