package com.finora.service;

import com.finora.dao.SecurityLogDAO;
import com.finora.dao.TransactionDAO;
import com.finora.dao.UserDAO;
import com.finora.exception.AuthenticationException;
import com.finora.exception.AuthorizationException;
import com.finora.model.AdminReport;
import com.finora.model.BaseUser;
import com.finora.model.FinancialTransaction;
import com.finora.model.UserReport;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Builds role-appropriate summary reports from the transaction and audit DAOs. */
public final class ReportService {
    private final UserDAO users;
    private final TransactionDAO transactions;
    private final SecurityLogDAO logs;

    public ReportService(UserDAO users, TransactionDAO transactions, SecurityLogDAO logs) {
        this.users = users;
        this.transactions = transactions;
        this.logs = logs;
    }

    public AdminReport adminReport(BaseUser actor) {
        BaseUser current = currentUser(actor);
        if (!current.canManageUsers()) {
            throw new AuthorizationException("Administrator access is required.");
        }
        return new AdminReport(users.countAll(), users.countActive(), transactions.countAll(),
                logs.count(), transactions.totalsByCurrency(), logs.countsByEvent(), logs.recent(25));
    }

    public UserReport userReport(BaseUser actor) {
        BaseUser current = currentUser(actor);
        if (current.canManageUsers()) {
            throw new AuthorizationException("Regular user access is required.");
        }
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = today.withDayOfMonth(today.lengthOfMonth());
        String currency = current.getPreferredCurrency();
        List<FinancialTransaction> all = transactions.findByUser(current.getId());

        Map<String, BigDecimal> categories = all.stream()
                .filter(transaction -> transaction.currency().equals(currency)
                        && transaction.type().equals("EXPENSE")
                        && !transaction.date().isBefore(monthStart)
                        && !transaction.date().isAfter(monthEnd))
                .collect(Collectors.groupingBy(FinancialTransaction::category, LinkedHashMap::new,
                        Collectors.mapping(FinancialTransaction::amount,
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))));

        BigDecimal income = transactions.sum(
                current.getId(), currency, "INCOME", monthStart, monthEnd);
        BigDecimal expense = transactions.sum(
                current.getId(), currency, "EXPENSE", monthStart, monthEnd);
        Map<String, BigDecimal> monthly = new LinkedHashMap<>();
        for (int offset = 5; offset >= 0; offset--) {
            LocalDate first = today.minusMonths(offset).withDayOfMonth(1);
            LocalDate last = first.withDayOfMonth(first.lengthOfMonth());
            String label = first.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                    + " " + first.getYear();
            BigDecimal monthIncome = transactions.sum(
                    current.getId(), currency, "INCOME", first, last);
            BigDecimal monthExpense = transactions.sum(
                    current.getId(), currency, "EXPENSE", first, last);
            monthly.put(label, monthIncome.subtract(monthExpense));
        }
        return new UserReport(currency, categories, income, expense,
                income.subtract(expense), monthly);
    }

    private BaseUser currentUser(BaseUser actor) {
        if (actor == null) {
            throw new AuthenticationException("Sign in before opening reports.");
        }
        BaseUser current = users.findById(actor.getId())
                .orElseThrow(() -> new AuthenticationException(
                        "This account session is no longer valid. Sign in again."));
        if (!current.isActive()) {
            throw new AuthenticationException("This account is inactive. Sign in again.");
        }
        return current;
    }
}
