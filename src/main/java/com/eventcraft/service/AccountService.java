package com.eventcraft.service;

import com.eventcraft.model.AppUser;
import com.eventcraft.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AccountService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void register(String name, String email, String password) {
        boolean firstUser = users.count() == 0;
        long id = users.insert(name, email, passwordEncoder.encode(password));
        if (firstUser) users.assignLegacyEvents(id);
    }

    @Transactional
    public void updateProfile(AppUser user, String name, String newPassword) {
        users.updateName(user.getId(), name);
        if (newPassword != null && !newPassword.isBlank()) {
            users.updatePassword(user.getId(), passwordEncoder.encode(newPassword));
        }
    }

    public boolean passwordMatches(AppUser user, String password) {
        return passwordEncoder.matches(password, user.getPasswordHash());
    }
}
