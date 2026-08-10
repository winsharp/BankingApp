package com.bank.dao.mongo;

import com.bank.dao.AccountDao;
import com.bank.dao.DaoException;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Indexes;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;

/**
 * MongoDB-backed {@link AccountDao}.
 *
 * Collection: "accounts"
 * Document shape:
 * {
 *   _id: ObjectId,
 *   customerId: string (references customers._id, indexed),
 *   type: "CHECKING" | "SAVINGS",
 *   balance: Decimal128,
 *   status: "ACTIVE" | "CLOSED",
 *   createdAt: Date
 * }
 *
 * References rather than embedding were chosen here (accounts reference
 * their owning customer by id) instead of embedding accounts inside the
 * customer document, because accounts are frequently read, updated, and
 * queried independently of the customer profile, and a customer's account
 * list can grow - keeping them as their own collection mirrors the
 * PostgreSQL foreign-key design and keeps the two implementations behaving
 * the same way from the service layer's point of view.
 */
public class MongoAccountDao implements AccountDao {

    private static final String COLLECTION = "accounts";

    private MongoCollection<Document> collection() {
        MongoCollection<Document> col = MongoConnectionManager.getDatabase().getCollection(COLLECTION);
        col.createIndex(Indexes.ascending("customerId"));
        return col;
    }

    @Override
    public Account create(Account account) throws DaoException {
        Document doc = new Document()
                .append("customerId", account.getCustomerId())
                .append("type", account.getType().name())
                .append("balance", new Decimal128(account.getBalance()))
                .append("status", account.getStatus().name())
                .append("createdAt", Date.from(Instant.now()));
        try {
            collection().insertOne(doc);
            account.setId(doc.getObjectId("_id").toHexString());
            return account;
        } catch (MongoException e) {
            throw new DaoException("Failed to create account: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Account> findById(String id) throws DaoException {
        try {
            Document doc = collection().find(Filters.eq("_id", toObjectId(id))).first();
            return doc == null ? Optional.empty() : Optional.of(mapDocument(doc));
        } catch (MongoException e) {
            throw new DaoException("Failed to find account by id: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Account> findByCustomerId(String customerId) throws DaoException {
        try {
            List<Account> results = new ArrayList<>();
            for (Document doc : collection().find(Filters.eq("customerId", customerId))) {
                results.add(mapDocument(doc));
            }
            return results;
        } catch (MongoException e) {
            throw new DaoException("Failed to find accounts for customer: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(Account account) throws DaoException {
        try {
            Document update = new Document("$set", new Document()
                    .append("balance", new Decimal128(account.getBalance()))
                    .append("status", account.getStatus().name()));
            var result = collection().updateOne(Filters.eq("_id", toObjectId(account.getId())), update);
            if (result.getMatchedCount() == 0) {
                throw new DaoException("No account found with id " + account.getId());
            }
        } catch (MongoException e) {
            throw new DaoException("Failed to update account: " + e.getMessage(), e);
        }
    }

    private ObjectId toObjectId(String id) throws DaoException {
        try {
            return new ObjectId(id);
        } catch (IllegalArgumentException e) {
            throw new DaoException("Invalid account id: " + id, e);
        }
    }

    private Account mapDocument(Document doc) {
        Date createdAt = doc.getDate("createdAt");
        BigDecimal balance = doc.get("balance", Decimal128.class).bigDecimalValue();
        return new Account(
                doc.getObjectId("_id").toHexString(),
                doc.getString("customerId"),
                AccountType.valueOf(doc.getString("type")),
                balance,
                AccountStatus.valueOf(doc.getString("status")),
                createdAt != null ? createdAt.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime() : null
        );
    }
}
