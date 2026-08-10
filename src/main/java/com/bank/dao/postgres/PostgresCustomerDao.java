package com.bank.dao.postgres;

import com.bank.dao.CustomerDao;
import com.bank.dao.DaoException;
import com.bank.model.Customer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Optional;

public class PostgresCustomerDao implements CustomerDao {

    @Override
    public Customer create(Customer customer) throws DaoException {
        String sql = "INSERT INTO customers (username, password_hash, full_name, email) " +
                "VALUES (?, ?, ?, ?)";
        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, customer.getUsername());
            ps.setString(2, customer.getPasswordHash());
            ps.setString(3, customer.getFullName());
            ps.setString(4, customer.getEmail());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    customer.setId(String.valueOf(keys.getInt(1)));
                }
            }
            return customer;
        } catch (SQLException e) {
            throw new DaoException("Failed to create customer: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Customer> findById(String id) throws DaoException {
        String sql = "SELECT id, username, password_hash, full_name, email, created_at " +
                "FROM customers WHERE id = ?";
        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, Integer.parseInt(id));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException | NumberFormatException e) {
            throw new DaoException("Failed to find customer by id: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Customer> findByUsername(String username) throws DaoException {
        String sql = "SELECT id, username, password_hash, full_name, email, created_at " +
                "FROM customers WHERE username = ?";
        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Failed to find customer by username: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean existsByUsername(String username) throws DaoException {
        String sql = "SELECT 1 FROM customers WHERE username = ?";
        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DaoException("Failed to check username existence: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(Customer customer) throws DaoException {
        String sql = "UPDATE customers SET full_name = ?, email = ? WHERE id = ?";
        try (Connection conn = PostgresConnectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, customer.getFullName());
            ps.setString(2, customer.getEmail());
            ps.setInt(3, Integer.parseInt(customer.getId()));

            int updated = ps.executeUpdate();
            if (updated == 0) {
                throw new DaoException("No customer found with id " + customer.getId());
            }
        } catch (SQLException | NumberFormatException e) {
            throw new DaoException("Failed to update customer: " + e.getMessage(), e);
        }
    }

    private Customer mapRow(ResultSet rs) throws SQLException {
        Timestamp createdAt = rs.getTimestamp("created_at");
        return new Customer(
                String.valueOf(rs.getInt("id")),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("full_name"),
                rs.getString("email"),
                createdAt != null ? createdAt.toLocalDateTime() : null
        );
    }
}
