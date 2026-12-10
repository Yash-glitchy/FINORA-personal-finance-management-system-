package com.finora.service;

import com.finora.config.AppConfig;
import com.finora.dao.SecurityLogDAO;
import com.finora.dao.SettingsDAO;
import com.finora.dao.UserDAO;
import com.finora.exception.AuthenticationException;
import com.finora.exception.AuthorizationException;
import com.finora.exception.ValidationException;
import com.finora.model.BaseUser;
import com.finora.security.PasswordHasher;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Applies admin-only account and local application preference changes. */
public final class AdminService {
    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+-]+@(?:demo|[A-Za-z0-9.-]+\\.[A-Za-z]{2,})$");

    private final UserDAO users;
    private final SettingsDAO settings;
    private final SecurityLogDAO logs;

    public AdminService(UserDAO users, SettingsDAO settings, SecurityLogDAO logs) {
        this.users = users;
        this.settings = settings;
        this.logs = logs;
    }

    private BaseUser requireAdmin(BaseUser actor) {
        if (actor == null) {
            throw new AuthorizationException("Administrator access is required.");
        }
        BaseUser current = users.findById(actor.getId())
                .orElseThrow(() -> new AuthenticationException(
                        "This account session is no longer valid. Sign in again."));
        if (!current.isActive()) {
            throw new AuthenticationException("This account is inactive. Sign in again.");
        }
        if (!current.canManageUsers()) {
            throw new AuthorizationException("Administrator access is required.");
        }
        return current;
    }

    public List<BaseUser> users(BaseUser actor) {
        requireAdmin(actor);
        return users.findAll();
    }

    public BaseUser createUser(
            BaseUser actor, String name, String email, String password, String role, String currency) {
        BaseUser current = requireAdmin(actor);
        String cleanName = AuthService.required(name, "Full name");
        String cleanEmail = cleanEmail(email);
        validateRole(role);
        validateCurrency(currency);
        AuthService.validatePassword(password, Integer.parseInt(settings.get("password_min_length", "8")));

        BaseUser created = users.create(
                cleanName, cleanEmail, PasswordHasher.hash(password), role, currency);
        logs.add(current.getId(), current.getEmail(), "USER_CREATED",
                "Created account " + cleanEmail + " as " + role);
        return created;
    }

    public void updateUser(
            BaseUser actor, long id, String name, String email, String role,
            boolean active, String currency) {
        BaseUser current = requireAdmin(actor);
        String cleanName = AuthService.required(name, "Full name");
        String cleanEmail = cleanEmail(email);
        validateRole(role);
        validateCurrency(currency);

        BaseUser target = users.findById(id)
                .orElseThrow(() -> new ValidationException("Account no longer exists."));
        if (id == current.getId()) {
            throw new ValidationException(
                    "Use Profile to change the signed-in administrator's personal details.");
        }
        if (target.canManageUsers() && target.isActive()
                && (!active || !role.equals("ADMIN")) && users.countActiveAdmins() <= 1) {
            throw new ValidationException("Keep at least one active administrator account.");
        }
        users.updateAccount(id, cleanName, cleanEmail, role, active, currency);
        logs.add(current.getId(), current.getEmail(), "USER_UPDATED", "Updated account " + cleanEmail);
    }

    public void deleteUser(BaseUser actor, long id) {
        BaseUser current = requireAdmin(actor);
        if (id == current.getId()) {
            throw new ValidationException("You cannot delete the signed-in administrator.");
        }
        BaseUser target = users.findById(id)
                .orElseThrow(() -> new ValidationException("Account no longer exists."));
        if (target.canManageUsers() && target.isActive() && users.countActiveAdmins() <= 1) {
            throw new ValidationException("Keep at least one active administrator account.");
        }
        users.delete(id);
        logs.add(current.getId(), current.getEmail(), "USER_DELETED",
                "Deleted account " + target.getEmail());
    }

    public List<String> supported() {
        return settings.supportedCurrencies();
    }

    public String defaultCurrency(BaseUser actor) {
        requireAdmin(actor);
        return settings.get("default_currency", "INR");
    }

    public int warningThreshold(BaseUser actor) {
        requireAdmin(actor);
        return Integer.parseInt(settings.get("budget_warning_threshold", "80"));
    }

    public void saveSettings(
            BaseUser actor, String defaultCurrency, String supportedCsv,
            String threshold, String minLength, String timeout) {
        BaseUser current = requireAdmin(actor);
        Set<String> codes = new LinkedHashSet<>();
        for (String value : supportedCsv.split(",")) {
            String code = value.trim().toUpperCase(Locale.ROOT);
            if (!code.isBlank()) {
                codes.add(code);
            }
        }
        if (codes.isEmpty() || codes.stream().anyMatch(code -> !AppConfig.CURRENCIES.containsKey(code))) {
            throw new ValidationException(
                    "Supported currencies must use codes INR, USD, EUR, GBP, or AED.");
        }
        String defaultCode = defaultCurrency.trim().toUpperCase(Locale.ROOT);
        if (!codes.contains(defaultCode)) {
            throw new ValidationException("The default currency must be in the supported currency list.");
        }

        int warning = integerInRange(threshold, "Budget warning threshold", 1, 100);
        int passwordLength = integerInRange(minLength, "Password minimum length", 8, 64);
        int sessionMinutes = integerInRange(timeout, "Session timeout", 1, 240);

        Map<String, String> updates = new LinkedHashMap<>();
        updates.put("default_currency", defaultCode);
        updates.put("supported_currencies", String.join(",", codes));
        updates.put("budget_warning_threshold", String.valueOf(warning));
        updates.put("password_min_length", String.valueOf(passwordLength));
        updates.put("session_timeout_minutes", String.valueOf(sessionMinutes));
        settings.setAll(updates);
        logs.add(current.getId(), current.getEmail(), "SETTINGS_CHANGED",
                "Updated application preferences and local policy values");
    }

    private String cleanEmail(String email) {
        String clean = AuthService.required(email, "Email").toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(clean).matches()) {
            throw new ValidationException("Enter a valid email address.");
        }
        return clean;
    }

    private void validateRole(String role) {
        if (!Set.of("ADMIN", "USER").contains(role)) {
            throw new ValidationException("Choose a valid account role.");
        }
    }

    private void validateCurrency(String currency) {
        if (!supported().contains(currency)) {
            throw new ValidationException("Choose a supported currency.");
        }
    }

    private static int integerInRange(String raw, String label, int min, int max) {
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < min || value > max) {
                throw new NumberFormatException();
            }
            return value;
        } catch (RuntimeException ex) {
            throw new ValidationException(label + " must be between " + min + " and " + max + ".");
        }
    }
}
