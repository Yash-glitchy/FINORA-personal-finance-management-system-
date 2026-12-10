package com.finora.database;

import com.finora.dao.SecurityLogDAO;
import com.finora.dao.SettingsDAO;
import com.finora.security.DemoCredentials;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseSchemaTest {
    @BeforeEach
    void setUp() {
        DatabaseManager.initialize();
    }

    @AfterEach
    void tearDown() {
        DatabaseManager.shutdown();
    }

    @Test
    void schemaRejectsUnsupportedCurrencyAndPreservesAuditRowsOnUserDelete() throws Exception {
        long userId = scalar("SELECT user_id FROM users WHERE email='" + DemoCredentials.userEmail() + "'");
        try (Connection connection = DatabaseManager.getConnection();
             Statement statement = connection.createStatement()) {
            assertThrows(SQLException.class, () -> statement.executeUpdate(
                    "UPDATE users SET preferred_currency='JPY' WHERE user_id=" + userId));
        }

        new SecurityLogDAO().add(userId, DemoCredentials.userEmail(), "DELETE_CASCADE_TEST", "test row");
        try (Connection connection = DatabaseManager.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM users WHERE user_id=" + userId);
        }

        assertEquals(0, scalar("SELECT COUNT(*) FROM transactions WHERE user_id=" + userId));
        assertEquals(0, scalar("SELECT COUNT(*) FROM budgets WHERE user_id=" + userId));
        assertEquals(0, scalar("SELECT COUNT(*) FROM financial_goals WHERE user_id=" + userId));
        assertEquals(1, scalar("SELECT COUNT(*) FROM security_logs "
                + "WHERE event_type='DELETE_CASCADE_TEST' AND actor_user_id IS NULL"));
    }

    @Test
    void settingsDaoWritesMultipleValuesInOneCall() {
        SettingsDAO settings = new SettingsDAO();
        settings.setAll(Map.of("test_key_one", "one", "test_key_two", "two"));
        assertEquals("one", settings.get("test_key_one", "missing"));
        assertEquals("two", settings.get("test_key_two", "missing"));
    }

    private static long scalar(String sql) throws SQLException {
        try (Connection connection = DatabaseManager.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getLong(1);
        }
    }
}
