package com.finora.service;

import com.finora.dao.BudgetDAO;
import com.finora.dao.FinancialGoalDAO;
import com.finora.dao.SecurityLogDAO;
import com.finora.dao.SettingsDAO;
import com.finora.dao.TransactionDAO;
import com.finora.dao.UserDAO;
import com.finora.exception.AuthenticationException;
import com.finora.exception.AuthorizationException;
import com.finora.exception.ValidationException;
import com.finora.model.BaseUser;
import com.finora.model.Budget;
import com.finora.model.FinancialGoal;
import com.finora.model.FinancialTransaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;

public final class FinanceService {
    private final TransactionDAO transactions;
    private final BudgetDAO budgets;
    private final FinancialGoalDAO goals;
    private final SecurityLogDAO logs;
    private final DashboardService dashboard;
    private final SettingsDAO settings;
    private final UserDAO users;

    public FinanceService(
            TransactionDAO transactions,
            BudgetDAO budgets,
            FinancialGoalDAO goals,
            SecurityLogDAO logs,
            DashboardService dashboard,
            SettingsDAO settings,
            UserDAO users) {
        this.transactions = transactions;
        this.budgets = budgets;
        this.goals = goals;
        this.logs = logs;
        this.dashboard = dashboard;
        this.settings = settings;
        this.users = users;
    }

    public FinanceService(
            TransactionDAO transactions,
            BudgetDAO budgets,
            FinancialGoalDAO goals,
            SecurityLogDAO logs,
            DashboardService dashboard,
            SettingsDAO settings) {
        this(transactions, budgets, goals, logs, dashboard, settings, new UserDAO());
    }

    public java.util.List<FinancialTransaction> transactions(BaseUser actor) {
        BaseUser current = requireRegular(actor);
        return transactions.findByUser(current.getId());
    }

    public FinancialTransaction saveTransaction(
            BaseUser actor,
            long id,
            String description,
            String amount,
            String category,
            String currency,
            LocalDate date,
            String type,
            String notes) {
        BaseUser current = requireRegular(actor);
        String cleanDescription = AuthService.required(description, "Description");
        String cleanCategory = AuthService.required(category, "Category");
        if (date == null) {
            throw new ValidationException("Choose a transaction date.");
        }

        BigDecimal value = parsePositive(amount, "Amount");
        if (!Set.of("INCOME", "EXPENSE").contains(type)) {
            throw new ValidationException("Choose income or expense.");
        }

        FinancialTransaction existing = id == 0
                ? null
                : transactions.findByUser(current.getId()).stream()
                        .filter(transaction -> transaction.id() == id)
                        .findFirst()
                        .orElseThrow(() -> new AuthorizationException(
                                "Transaction is missing or belongs to another account."));
        validateCurrency(currency, existing == null ? null : existing.currency());

        FinancialTransaction saved = transactions.save(new FinancialTransaction(
                id,
                current.getId(),
                cleanDescription,
                value,
                currency,
                cleanCategory,
                date,
                type,
                notes == null ? "" : notes.trim()));

        logs.add(current.getId(), current.getEmail(),
                id == 0 ? "TRANSACTION_CREATED" : "TRANSACTION_UPDATED",
                "Transaction " + saved.id() + " saved");
        dashboard.invalidate(current.getId());
        return saved;
    }

    public void deleteTransaction(BaseUser actor, long id) {
        BaseUser current = requireRegular(actor);
        transactions.delete(id, current.getId());
        logs.add(current.getId(), current.getEmail(), "TRANSACTION_DELETED",
                "Transaction " + id + " deleted");
        dashboard.invalidate(current.getId());
    }

    public java.util.List<Budget> budgets(BaseUser actor) {
        BaseUser current = requireRegular(actor);
        return budgets.findByUser(current.getId());
    }

    public Budget saveBudget(
            BaseUser actor,
            long id,
            String name,
            String category,
            String amount,
            String currency,
            LocalDate start,
            LocalDate end) {
        BaseUser current = requireRegular(actor);
        String cleanName = AuthService.required(name, "Budget name");
        String cleanCategory = AuthService.required(category, "Category");
        BigDecimal value = parsePositive(amount, "Budget amount");
        if (start == null || end == null || end.isBefore(start)) {
            throw new ValidationException("Budget end date must be on or after its start date.");
        }

        Budget existing = id == 0
                ? null
                : budgets.findByUser(current.getId()).stream()
                        .filter(budget -> budget.id() == id)
                        .findFirst()
                        .orElseThrow(() -> new AuthorizationException(
                                "Budget is missing or belongs to another account."));
        validateCurrency(currency, existing == null ? null : existing.currency());

        Budget saved = budgets.save(new Budget(
                id, current.getId(), cleanName, cleanCategory, value,
                currency, start, end));
        dashboard.invalidate(current.getId());
        return saved;
    }

    public BigDecimal budgetSpend(BaseUser actor, Budget budget) {
        BaseUser current = requireRegular(actor);
        if (budget == null || budget.userId() != current.getId()) {
            throw new AuthorizationException("You may only access your own budgets.");
        }
        return transactions.categorySpend(
                current.getId(), budget.currency(), budget.category(),
                budget.startDate(), budget.endDate());
    }

    public void deleteBudget(BaseUser actor, long id) {
        BaseUser current = requireRegular(actor);
        budgets.delete(id, current.getId());
        dashboard.invalidate(current.getId());
    }

    public java.util.List<FinancialGoal> goals(BaseUser actor) {
        BaseUser current = requireRegular(actor);
        return goals.findByUser(current.getId()).stream().map(goal -> {
            FinancialGoal updated = refreshStatus(goal);
            if (!updated.status().equals(goal.status())) {
                goals.updateStatus(goal.id(), current.getId(), updated.status());
            }
            return updated;
        }).toList();
    }

    public FinancialGoal saveGoal(
            BaseUser actor,
            long id,
            String name,
            String description,
            String target,
            String saved,
            String currency,
            LocalDate deadline) {
        BaseUser current = requireRegular(actor);
        String cleanName = AuthService.required(name, "Goal name");
        BigDecimal targetValue = parsePositive(target, "Target amount");
        BigDecimal savedValue = parseNonNegative(saved, "Saved amount");
        if (deadline == null) {
            throw new ValidationException("Choose a goal deadline.");
        }

        FinancialGoal existing = id == 0
                ? null
                : goals.findByUser(current.getId()).stream()
                        .filter(goal -> goal.id() == id)
                        .findFirst()
                        .orElseThrow(() -> new AuthorizationException(
                                "Goal is missing or belongs to another account."));
        validateCurrency(currency, existing == null ? null : existing.currency());

        FinancialGoal goal = new FinancialGoal(
                id,
                current.getId(),
                cleanName,
                description == null ? "" : description.trim(),
                targetValue,
                savedValue,
                currency,
                deadline,
                "IN_PROGRESS");
        FinancialGoal savedGoal = goals.save(refreshStatus(goal));
        dashboard.invalidate(current.getId());
        return savedGoal;
    }

    public void deleteGoal(BaseUser actor, long id) {
        BaseUser current = requireRegular(actor);
        goals.delete(id, current.getId());
        dashboard.invalidate(current.getId());
    }

    private BaseUser requireRegular(BaseUser actor) {
        if (actor == null) {
            throw new AuthenticationException("Sign in before accessing financial records.");
        }
        BaseUser current = users.findById(actor.getId())
                .orElseThrow(() -> new AuthenticationException(
                        "This account session is no longer valid. Sign in again."));
        if (!current.isActive()) {
            throw new AuthenticationException(
                    "This account is inactive. Sign in again after an administrator reactivates it.");
        }
        if (current.canManageUsers()) {
            throw new AuthorizationException(
                    "This feature is available to regular users.");
        }
        return current;
    }

    private void validateCurrency(String currency, String existingCurrency) {
        if (currency == null
                || (!settings.supportedCurrencies().contains(currency)
                && !currency.equals(existingCurrency))) {
            throw new ValidationException(
                    "Choose a currently supported currency. Existing records keep their recorded currency.");
        }
    }

    private static FinancialGoal refreshStatus(FinancialGoal goal) {
        String status = goal.saved().compareTo(goal.target()) >= 0
                ? "COMPLETED"
                : goal.deadline().isBefore(LocalDate.now()) ? "OVERDUE" : "IN_PROGRESS";
        return new FinancialGoal(
                goal.id(), goal.userId(), goal.name(), goal.description(),
                goal.target(), goal.saved(), goal.currency(), goal.deadline(), status);
    }

    public static BigDecimal parsePositive(String raw, String label) {
        try {
            BigDecimal value = new BigDecimal(raw.trim());
            if (value.signum() <= 0) {
                throw new ValidationException(label + " must be greater than zero.");
            }
            return value;
        } catch (NumberFormatException | NullPointerException ex) {
            throw new ValidationException("Enter a valid " + label.toLowerCase(Locale.ROOT) + ".");
        }
    }

    public static BigDecimal parseNonNegative(String raw, String label) {
        try {
            BigDecimal value = new BigDecimal(raw.trim());
            if (value.signum() < 0) {
                throw new ValidationException(label + " cannot be negative.");
            }
            return value;
        } catch (NumberFormatException | NullPointerException ex) {
            throw new ValidationException("Enter a valid " + label.toLowerCase(Locale.ROOT) + ".");
        }
    }
}
