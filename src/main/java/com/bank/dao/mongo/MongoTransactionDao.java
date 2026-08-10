package com.bank.dao.mongo;

import com.bank.dao.DaoException;
import com.bank.dao.TransactionDao;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;
import com.mongodb.MongoException;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * MongoDB-backed {@link TransactionDao}.
 *
 * Collection: "transactions"
 * Document shape:
 * {
 *   _id: ObjectId,
 *   accountId: string,
 *   relatedAccountId: string | null,
 *   type: "DEPOSIT" | "WITHDRAWAL" | "TRANSFER_IN" | "TRANSFER_OUT",
 *   amount: Decimal128,
 *   resultingBalance: Decimal128,
 *   timestamp: Date,
 *   description: string | null
 * }
 *
 * Transactions are kept in their own collection rather than embedded in
 * the account document: an active account's history grows without bound
 * and would eventually exceed MongoDB's 16MB per-document limit if
 * embedded, so a separate collection indexed on { accountId, timestamp }
 * is used instead - the same one-collection-per-entity shape PostgreSQL
 * uses with its transactions table.
 */
public class MongoTransactionDao implements TransactionDao {

    private static final String COLLECTION = "transactions";

    private MongoCollection<Document> collection() {
        MongoCollection<Document> col = MongoConnectionManager.getDatabase().getCollection(COLLECTION);
        col.createIndex(Indexes.compoundIndex(Indexes.ascending("accountId"), Indexes.descending("timestamp")));
        return col;
    }

    @Override
    public Transaction create(Transaction transaction) throws DaoException {
        Document doc = new Document()
                .append("accountId", transaction.getAccountId())
                .append("relatedAccountId", transaction.getRelatedAccountId())
                .append("type", transaction.getType().name())
                .append("amount", new Decimal128(transaction.getAmount()))
                .append("resultingBalance", new Decimal128(transaction.getResultingBalance()))
                .append("timestamp", Date.from(Instant.now()))
                .append("description", transaction.getDescription());
        try {
            collection().insertOne(doc);
            transaction.setId(doc.getObjectId("_id").toHexString());
            transaction.setTimestamp(doc.getDate("timestamp").toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime());
            return transaction;
        } catch (MongoException e) {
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
        List<Bson> filters = new ArrayList<>();
        filters.add(Filters.eq("accountId", accountId));
        if (type != null) {
            filters.add(Filters.eq("type", type.name()));
        }
        if (from != null) {
            filters.add(Filters.gte("timestamp", Date.from(from.atZone(ZoneId.systemDefault()).toInstant())));
        }
        if (to != null) {
            filters.add(Filters.lte("timestamp", Date.from(to.atZone(ZoneId.systemDefault()).toInstant())));
        }

        try {
            List<Transaction> results = new ArrayList<>();
            FindIterable<Document> cursor = collection()
                    .find(Filters.and(filters))
                    .sort(Sorts.descending("timestamp"));
            for (Document doc : cursor) {
                results.add(mapDocument(doc));
            }
            return results;
        } catch (MongoException e) {
            throw new DaoException("Failed to fetch transaction history: " + e.getMessage(), e);
        }
    }

    private Transaction mapDocument(Document doc) {
        BigDecimal amount = doc.get("amount", Decimal128.class).bigDecimalValue();
        BigDecimal resultingBalance = doc.get("resultingBalance", Decimal128.class).bigDecimalValue();
        Date timestamp = doc.getDate("timestamp");
        return new Transaction(
                doc.getObjectId("_id").toHexString(),
                doc.getString("accountId"),
                doc.getString("relatedAccountId"),
                TransactionType.valueOf(doc.getString("type")),
                amount,
                resultingBalance,
                timestamp.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime(),
                doc.getString("description")
        );
    }
}
