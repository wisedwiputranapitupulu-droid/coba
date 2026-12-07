package com.eventcraft.model;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ProfileForm {
    @NotBlank(message = "Nama lengkap wajib diisi")
    @Size(min = 2, max = 100, message = "Nama harus terdiri dari 2–100 karakter")
    private String fullName;
    private String currentPassword;
    private String newPassword;
    private String confirmPassword;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getCurrentPassword() { return currentPassword; }
    public void setCurrentPassword(String currentPassword) { this.currentPassword = currentPassword; }
    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }
    @AssertTrue(message = "Konfirmasi password harus sama dengan password baru")
    public boolean isPasswordConfirmed() {
        return newPassword == null || newPassword.isBlank() || newPassword.equals(confirmPassword);
    }
    @AssertTrue(message = "Password harus minimal 8 karakter serta mengandung huruf dan angka")
    public boolean isNewPasswordStrong() {
        return newPassword == null || newPassword.isBlank()
                || (newPassword.length() >= 8 && newPassword.matches("^(?=.*[A-Za-z])(?=.*\\d).+$"));
    }
}
