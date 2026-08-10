package com.bank.dao.postgres;

import com.bank.dao.AccountDao;
import com.bank.dao.DaoException;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PostgresAccountDao implements AccountDao {

    @Override
    public Account create(Account account) throws DaoException {
        String sql = "INSERT INTO accounts (customer_id, type, balance, status) VALUES (?, ?, ?, ?)";
        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, Integer.parseInt(account.getCustomerId()));
            ps.setString(2, account.getType().name());
            ps.setBigDecimal(3, account.getBalance());
            ps.setString(4, account.getStatus().name());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    account.setId(String.valueOf(keys.getInt(1)));
                }
            }
            return account;
        } catch (SQLException e) {
            throw new DaoException("Failed to create account: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Account> findById(String id) throws DaoException {
        String sql = "SELECT id, customer_id, type, balance, status, created_at " +
                "FROM accounts WHERE id = ?";
        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, Integer.parseInt(id));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException | NumberFormatException e) {
            throw new DaoException("Failed to find account by id: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Account> findByCustomerId(String customerId) throws DaoException {
        String sql = "SELECT id, customer_id, type, balance, status, created_at " +
                "FROM accounts WHERE customer_id = ? ORDER BY created_at";
        List<Account> results = new ArrayList<>();
        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, Integer.parseInt(customerId));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
            return results;
        } catch (SQLException | NumberFormatException e) {
            throw new DaoException("Failed to find accounts for customer: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(Account account) throws DaoException {
        String sql = "UPDATE accounts SET balance = ?, status = ? WHERE id = ?";
        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setBigDecimal(1, account.getBalance());
            ps.setString(2, account.getStatus().name());
            ps.setInt(3, Integer.parseInt(account.getId()));

            int updated = ps.executeUpdate();
            if (updated == 0) {
                throw new DaoException("No account found with id " + account.getId());
            }
        } catch (SQLException | NumberFormatException e) {
            throw new DaoException("Failed to update account: " + e.getMessage(), e);
        }
    }

    private Account mapRow(ResultSet rs) throws SQLException {
        Timestamp createdAt = rs.getTimestamp("created_at");
        return new Account(
                String.valueOf(rs.getInt("id")),
                String.valueOf(rs.getInt("customer_id")),
                AccountType.valueOf(rs.getString("type")),
                rs.getBigDecimal("balance"),
                AccountStatus.valueOf(rs.getString("status")),
                createdAt != null ? createdAt.toLocalDateTime() : null
        );
    }
}
