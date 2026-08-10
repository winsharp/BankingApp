package com.bank.dao.mongo;

import com.bank.dao.CustomerDao;
import com.bank.dao.DaoException;
import com.bank.model.Customer;
import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.IndexOptions;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;
import java.util.Optional;

/**
 * MongoDB-backed {@link CustomerDao}.
 *
 * Collection: "customers"
 * Document shape:
 * {
 *   _id: ObjectId,
 *   username: string (unique index),
 *   passwordHash: string,
 *   fullName: string,
 *   email: string,
 *   createdAt: Date
 * }
 *
 * The unique index on username is what MongoDB uses to enforce the same
 * "no duplicate username" rule that the PostgreSQL schema enforces with a
 * UNIQUE column constraint.
 */
public class MongoCustomerDao implements CustomerDao {

    private static final String COLLECTION = "customers";

    private MongoCollection<Document> collection() {
        MongoCollection<Document> col = MongoConnectionManager.getDatabase().getCollection(COLLECTION);
        col.createIndex(Indexes.ascending("username"), new IndexOptions().unique(true));
        return col;
    }

    @Override
    public Customer create(Customer customer) throws DaoException {
        Document doc = new Document()
                .append("username", customer.getUsername())
                .append("passwordHash", customer.getPasswordHash())
                .append("fullName", customer.getFullName())
                .append("email", customer.getEmail())
                .append("createdAt", Date.from(Instant.now()));
        try {
            collection().insertOne(doc);
            customer.setId(doc.getObjectId("_id").toHexString());
            return customer;
        } catch (MongoException e) {
            throw new DaoException("Failed to create customer: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Customer> findById(String id) throws DaoException {
        try {
            Document doc = collection().find(Filters.eq("_id", toObjectId(id))).first();
            return doc == null ? Optional.empty() : Optional.of(mapDocument(doc));
        } catch (MongoException e) {
            throw new DaoException("Failed to find customer by id: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Customer> findByUsername(String username) throws DaoException {
        try {
            Document doc = collection().find(Filters.eq("username", username)).first();
            return doc == null ? Optional.empty() : Optional.of(mapDocument(doc));
        } catch (MongoException e) {
            throw new DaoException("Failed to find customer by username: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean existsByUsername(String username) throws DaoException {
        try {
            return collection().countDocuments(Filters.eq("username", username)) > 0;
        } catch (MongoException e) {
            throw new DaoException("Failed to check username existence: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(Customer customer) throws DaoException {
        try {
            Document update = new Document("$set", new Document()
                    .append("fullName", customer.getFullName())
                    .append("email", customer.getEmail()));
            var result = collection().updateOne(Filters.eq("_id", toObjectId(customer.getId())), update);
            if (result.getMatchedCount() == 0) {
                throw new DaoException("No customer found with id " + customer.getId());
            }
        } catch (MongoException e) {
            throw new DaoException("Failed to update customer: " + e.getMessage(), e);
        }
    }

    private ObjectId toObjectId(String id) throws DaoException {
        try {
            return new ObjectId(id);
        } catch (IllegalArgumentException e) {
            throw new DaoException("Invalid customer id: " + id, e);
        }
    }

    private Customer mapDocument(Document doc) {
        Date createdAt = doc.getDate("createdAt");
        return new Customer(
                doc.getObjectId("_id").toHexString(),
                doc.getString("username"),
                doc.getString("passwordHash"),
                doc.getString("fullName"),
                doc.getString("email"),
                createdAt != null ? createdAt.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime() : null
        );
    }
}
