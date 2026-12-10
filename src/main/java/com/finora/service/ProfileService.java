package com.finora.service;

import com.finora.dao.SecurityLogDAO;
import com.finora.dao.SettingsDAO;
import com.finora.dao.UserDAO;
import com.finora.exception.AuthenticationException;
import com.finora.exception.ValidationException;
import com.finora.model.BaseUser;
import com.finora.security.PasswordHasher;

import java.util.Locale;
import java.util.regex.Pattern;

/** Updates the signed-in account after verifying its current password. */
public final class ProfileService {
    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+-]+@(?:demo|[A-Za-z0-9.-]+\\.[A-Za-z]{2,})$");

    private final UserDAO users;
    private final SettingsDAO settings;
    private final SecurityLogDAO logs;

    public ProfileService(UserDAO users, SettingsDAO settings, SecurityLogDAO logs) {
        this.users = users;
        this.settings = settings;
        this.logs = logs;
    }

    public void update(
            BaseUser actor, String name, String email, String currency,
            String currentPassword, String newPassword) {
        if (actor == null) {
            throw new AuthenticationException("Sign in before updating a profile.");
        }
        BaseUser current = users.findById(actor.getId())
                .orElseThrow(() -> new AuthenticationException(
                        "This account session is no longer valid. Sign in again."));
        if (!current.isActive()) {
            throw new AuthenticationException("This account is inactive. Sign in again.");
        }

        String cleanName = AuthService.required(name, "Full name");
        String cleanEmail = AuthService.required(email, "Email").toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(cleanEmail).matches()) {
            throw new ValidationException("Enter a valid email address.");
        }
        if (!settings.supportedCurrencies().contains(currency)) {
            throw new ValidationException("Choose a supported currency.");
        }
        String passwordHash = users.passwordHash(current.getId());
        if (currentPassword == null || passwordHash == null
                || !PasswordHasher.verify(currentPassword, passwordHash)) {
            throw new AuthenticationException("Current password is incorrect.");
        }
        if (!cleanEmail.equalsIgnoreCase(current.getEmail())
                && users.findByEmail(cleanEmail).isPresent()) {
            throw new ValidationException("An account with that email already exists.");
        }

        String newHash = null;
        if (newPassword != null && !newPassword.isBlank()) {
            AuthService.validatePassword(
                    newPassword, Integer.parseInt(settings.get("password_min_length", "8")));
            newHash = PasswordHasher.hash(newPassword);
        }

        current.setName(cleanName);
        current.setEmail(cleanEmail);
        current.setPreferredCurrency(currency);
        users.updateProfile(current, newHash);
        actor.setName(cleanName);
        actor.setEmail(cleanEmail);
        actor.setPreferredCurrency(currency);
        logs.add(current.getId(), cleanEmail, "PROFILE_UPDATED",
                "Profile and preferences updated");
    }
}
