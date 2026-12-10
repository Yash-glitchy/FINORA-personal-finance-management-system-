package com.finora.security;

/** Demo-only credentials displayed on the sign-in page. Do not use for real accounts. */
public final class DemoCredentials {
    private static final String ADMIN_EMAIL = "admin@demo";
    private static final String USER_EMAIL = "user@demo";
    private static final String DEMO_PASSWORD = "password";

    private DemoCredentials() { }

    public static String adminEmail() {
        return ADMIN_EMAIL;
    }

    public static String userEmail() {
        return USER_EMAIL;
    }

    public static String adminPassword() {
        return DEMO_PASSWORD;
    }

    public static String userPassword() {
        return DEMO_PASSWORD;
    }
}
