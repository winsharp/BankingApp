package com.bank.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * An immutable-in-spirit record of a single ledger movement on an account.
 *
 * {@code relatedAccountId} is populated for transfers so a TRANSFER_OUT row
 * can reference the destination account (and vice versa for TRANSFER_IN).
 * {@code resultingBalance} freezes the account balance immediately after
 * the transaction, so history is not affected by later activity.
 */
public class Transaction {

    private String id;
    private String accountId;
    private String relatedAccountId;
    private TransactionType type;
    private BigDecimal amount;
    private BigDecimal resultingBalance;
    private LocalDateTime timestamp;
    private String description;

    public Transaction() {
    }

    public Transaction(String accountId, TransactionType type, BigDecimal amount,
                        BigDecimal resultingBalance, String relatedAccountId, String description) {
        this.accountId = accountId;
        this.type = type;
        this.amount = amount;
        this.resultingBalance = resultingBalance;
        this.relatedAccountId = relatedAccountId;
        this.description = description;
        this.timestamp = LocalDateTime.now();
    }

    public Transaction(String id, String accountId, String relatedAccountId, TransactionType type,
                        BigDecimal amount, BigDecimal resultingBalance, LocalDateTime timestamp,
                        String description) {
        this.id = id;
        this.accountId = accountId;
        this.relatedAccountId = relatedAccountId;
        this.type = type;
        this.amount = amount;
        this.resultingBalance = resultingBalance;
        this.timestamp = timestamp;
        this.description = description;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }

    public String getRelatedAccountId() {
        return relatedAccountId;
    }

    public void setRelatedAccountId(String relatedAccountId) {
        this.relatedAccountId = relatedAccountId;
    }

    public TransactionType getType() {
        return type;
    }

    public void setType(TransactionType type) {
        this.type = type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getResultingBalance() {
        return resultingBalance;
    }

    public void setResultingBalance(BigDecimal resultingBalance) {
        this.resultingBalance = resultingBalance;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transaction)) return false;
        Transaction that = (Transaction) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Transaction{id='" + id + "', accountId='" + accountId + "', type=" + type +
                ", amount=" + amount + ", resultingBalance=" + resultingBalance +
                ", timestamp=" + timestamp + "}";
    }
}
