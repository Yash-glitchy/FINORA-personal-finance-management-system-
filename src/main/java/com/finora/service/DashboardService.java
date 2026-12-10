package com.finora.service;

import com.finora.dao.BudgetDAO;
import com.finora.dao.FinancialGoalDAO;
import com.finora.dao.TransactionDAO;
import com.finora.dao.UserDAO;
import com.finora.exception.AuthenticationException;
import com.finora.model.BaseUser;
import com.finora.model.Budget;
import com.finora.model.DashboardSummary;
import com.finora.model.FinancialGoal;
import com.finora.model.FinancialTransaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Builds and caches the dashboard summary for an active account. */
public final class DashboardService {
    private final TransactionDAO transactions;
    private final BudgetDAO budgets;
    private final FinancialGoalDAO goals;
    private final UserDAO users;
    private final Map<Long, DashboardSummary> cache = new HashMap<>();

    public DashboardService(TransactionDAO transactions, BudgetDAO budgets, FinancialGoalDAO goals) {
        this(transactions, budgets, goals, new UserDAO());
    }

    public DashboardService(
            TransactionDAO transactions, BudgetDAO budgets,
            FinancialGoalDAO goals, UserDAO users) {
        this.transactions = transactions;
        this.budgets = budgets;
        this.goals = goals;
        this.users = users;
    }

    public DashboardSummary load(BaseUser actor) {
        BaseUser current = activeUser(actor);
        String currency = current.getPreferredCurrency();
        synchronized (cache) {
            DashboardSummary cached = cache.get(current.getId());
            if (cached != null && cached.currency().equals(currency)) {
                return cached;
            }
        }

        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = today.withDayOfMonth(today.lengthOfMonth());
        BigDecimal income = transactions.sum(
                current.getId(), currency, "INCOME", LocalDate.of(1970, 1, 1), today);
        BigDecimal expense = transactions.sum(
                current.getId(), currency, "EXPENSE", LocalDate.of(1970, 1, 1), today);

        List<Budget> currentBudgets = budgets.findByUser(current.getId()).stream()
                .filter(budget -> budget.currency().equals(currency)
                        && !budget.endDate().isBefore(monthStart)
                        && !budget.startDate().isAfter(monthEnd))
                .toList();
        BigDecimal budgetTotal = currentBudgets.stream()
                .map(Budget::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal budgetSpend = currentBudgets.stream()
                .map(budget -> transactions.categorySpend(current.getId(), currency,
                        budget.category(), budget.startDate(), budget.endDate()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal savedForOpenGoals = BigDecimal.ZERO;
        BigDecimal targetForOpenGoals = BigDecimal.ZERO;
        for (FinancialGoal goal : goals.findByUser(current.getId())) {
            if (goal.currency().equals(currency) && !goal.status().equals("COMPLETED")) {
                savedForOpenGoals = savedForOpenGoals.add(goal.saved());
                targetForOpenGoals = targetForOpenGoals.add(goal.target());
            }
        }

        List<FinancialTransaction> recentTransactions = transactions.findByUser(current.getId())
                .stream()
                .limit(6)
                .toList();
        DashboardSummary summary = new DashboardSummary(
                currency,
                income,
                expense,
                income.subtract(expense),
                budgetTotal,
                budgetTotal.subtract(budgetSpend),
                savedForOpenGoals,
                targetForOpenGoals,
                transactions.categoryTotals(current.getId(), currency, monthStart, monthEnd),
                recentTransactions);
        synchronized (cache) {
            cache.put(current.getId(), summary);
        }
        return summary;
    }

    public void invalidate(long userId) {
        synchronized (cache) {
            cache.remove(userId);
        }
    }

    private BaseUser activeUser(BaseUser actor) {
        if (actor == null) {
            throw new AuthenticationException("Sign in before opening the dashboard.");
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
