package com.eventcraft.controller;

import com.eventcraft.model.AppUser;
import com.eventcraft.model.ProfileForm;
import com.eventcraft.model.RegisterForm;
import com.eventcraft.repository.UserRepository;
import com.eventcraft.service.AccountService;
import com.eventcraft.service.EventService;
import jakarta.validation.Valid;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AccountController {
    private final AccountService accounts;
    private final UserRepository users;
    private final EventService events;

    public AccountController(AccountService accounts, UserRepository users, EventService events) {
        this.accounts = accounts;
        this.users = users;
        this.events = events;
    }

    @org.springframework.web.bind.annotation.ModelAttribute("aiEnabled")
    public boolean aiEnabled() { return events.isAiEnabled(); }
    @org.springframework.web.bind.annotation.ModelAttribute("aiStatus")
    public com.eventcraft.service.AiStatus aiStatus() { return events.getAiStatus(); }
    @org.springframework.web.bind.annotation.ModelAttribute("aiStatusReason")
    public String aiStatusReason() { return events.getAiStatusReason(); }

    @org.springframework.web.bind.annotation.ModelAttribute("fullName")
    public String fullName(Authentication authentication) {
        return isSignedIn(authentication)
                ? users.findByEmail(authentication.getName()).map(AppUser::getFullName).orElse("Pengguna")
                : "Pengguna";
    }

    @GetMapping("/login")
    public String login(Authentication authentication) {
        return isSignedIn(authentication) ? "redirect:/" : "login";
    }

    @GetMapping("/register")
    public String registerPage(Authentication authentication, Model model) {
        if (isSignedIn(authentication)) return "redirect:/";
        if (!model.containsAttribute("registerForm")) model.addAttribute("registerForm", new RegisterForm());
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("registerForm") RegisterForm form,
                           BindingResult errors, RedirectAttributes redirect) {
        String email = form.getEmail() == null ? "" : form.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        if (!email.isBlank() && users.existsByEmail(email)) {
            errors.rejectValue("email", "duplicate", "Email sudah terdaftar");
        }
        if (errors.hasErrors()) {
            form.setPassword(null);
            form.setConfirmPassword(null);
            return "register";
        }
        try {
            accounts.register(form.getFullName(), email, form.getPassword());
        } catch (DuplicateKeyException exception) {
            errors.rejectValue("email", "duplicate", "Email sudah terdaftar");
            form.setPassword(null);
            form.setConfirmPassword(null);
            return "register";
        }
        redirect.addFlashAttribute("success", "Akun berhasil dibuat, silakan masuk");
        return "redirect:/login";
    }

    @GetMapping("/profile")
    public String profile(Authentication authentication, Model model) {
        AppUser user = currentUser(authentication);
        if (!model.containsAttribute("profileForm")) {
            ProfileForm form = new ProfileForm();
            form.setFullName(user.getFullName());
            model.addAttribute("profileForm", form);
        }
        model.addAttribute("user", user);
        model.addAttribute("aiModel", events.getAiModel());
        model.addAttribute("aiKeyDetected", events.hasAiKey());
        model.addAttribute("aiKeyLength", events.getAiKeyLength());
        return "profile";
    }

    @PostMapping("/profile")
    public String updateProfile(Authentication authentication,
            @Valid @ModelAttribute("profileForm") ProfileForm form, BindingResult errors,
            RedirectAttributes redirect, Model model) {
        AppUser user = currentUser(authentication);
        boolean changingPassword = form.getNewPassword() != null && !form.getNewPassword().isBlank();
        if (changingPassword && (form.getCurrentPassword() == null || form.getCurrentPassword().isBlank()
                || !accounts.passwordMatches(user, form.getCurrentPassword()))) {
            errors.rejectValue("currentPassword", "invalid", "Password lama tidak sesuai");
        }
        if (!changingPassword && form.getCurrentPassword() != null && !form.getCurrentPassword().isBlank()) {
            errors.rejectValue("newPassword", "required", "Isi password baru untuk mengubah password");
        }
        if (errors.hasErrors()) {
            form.setCurrentPassword(null);
            form.setNewPassword(null);
            form.setConfirmPassword(null);
            model.addAttribute("user", user);
            return "profile";
        }
        accounts.updateProfile(user, form.getFullName(), changingPassword ? form.getNewPassword() : null);
        redirect.addFlashAttribute("message", "Profil berhasil diperbarui.");
        return "redirect:/profile";
    }

    @PostMapping("/ai/status/test")
    public String testAiConnection(RedirectAttributes redirect) {
        try {
            String result = events.testAiConnection();
            redirect.addFlashAttribute("aiTestMessage", "Tes berhasil: " + result);
        } catch (RuntimeException exception) {
            redirect.addFlashAttribute("aiTestMessage", "Tes gagal: " + exception.getMessage());
        }
        return "redirect:/profile";
    }

    private AppUser currentUser(Authentication authentication) {
        return users.findByEmail(authentication.getName()).orElseThrow();
    }

    private boolean isSignedIn(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }
}
