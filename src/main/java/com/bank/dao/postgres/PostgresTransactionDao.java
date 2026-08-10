package com.bank.dao.postgres;

import com.bank.dao.DaoException;
import com.bank.dao.TransactionDao;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class PostgresTransactionDao implements TransactionDao {

    @Override
    public Transaction create(Transaction transaction) throws DaoException {
        String sql = "INSERT INTO transactions " +
                "(account_id, related_account_id, type, amount, resulting_balance, description) " +
                "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, Integer.parseInt(transaction.getAccountId()));
            if (transaction.getRelatedAccountId() != null) {
                ps.setInt(2, Integer.parseInt(transaction.getRelatedAccountId()));
            } else {
                ps.setNull(2, java.sql.Types.INTEGER);
            }
            ps.setString(3, transaction.getType().name());
            ps.setBigDecimal(4, transaction.getAmount());
            ps.setBigDecimal(5, transaction.getResultingBalance());
            ps.setString(6, transaction.getDescription());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    transaction.setId(String.valueOf(keys.getInt(1)));
                }
            }
            return transaction;
        } catch (SQLException e) {
            throw new DaoException("Failed to record transaction: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Transaction> findByAccountId(String accountId) throws DaoException {
        return findByAccountId(accountId, null, null, null);
    }

    @Override
    public List<Transaction> findByAccountId(String accountId, TransactionType type,
                                              LocalDateTime from, LocalDateTime to) throws DaoException {
        StringBuilder sql = new StringBuilder(
                "SELECT id, account_id, related_account_id, type, amount, resulting_balance, " +
                        "\"timestamp\", description FROM transactions WHERE account_id = ?");
        if (type != null) sql.append(" AND type = ?");
        if (from != null) sql.append(" AND \"timestamp\" >= ?");
        if (to != null) sql.append(" AND \"timestamp\" <= ?");
        sql.append(" ORDER BY \"timestamp\" DESC");

        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int idx = 1;
            ps.setInt(idx++, Integer.parseInt(accountId));
            if (type != null) ps.setString(idx++, type.name());
            if (from != null) ps.setTimestamp(idx++, Timestamp.valueOf(from));
            if (to != null) ps.setTimestamp(idx++, Timestamp.valueOf(to));

            List<Transaction> results = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
            return results;
        } catch (SQLException | NumberFormatException e) {
            throw new DaoException("Failed to fetch transaction history: " + e.getMessage(), e);
        }
    }

    private Transaction mapRow(ResultSet rs) throws SQLException {
        int relatedId = rs.getInt("related_account_id");
        boolean relatedIsNull = rs.wasNull();
        return new Transaction(
                String.valueOf(rs.getInt("id")),
                String.valueOf(rs.getInt("account_id")),
                relatedIsNull ? null : String.valueOf(relatedId),
                TransactionType.valueOf(rs.getString("type")),
                rs.getBigDecimal("amount"),
                rs.getBigDecimal("resulting_balance"),
                rs.getTimestamp("timestamp").toLocalDateTime(),
                rs.getString("description")
        );
    }
}
