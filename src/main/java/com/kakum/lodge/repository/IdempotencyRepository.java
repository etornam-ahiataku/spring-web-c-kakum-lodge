package com.kakum.lodge.repository;

import com.kakum.lodge.model.IdempotencyRecord;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Idempotency-Key -> outcome of the first successful request. In production this would be a
 * table with a unique constraint on the key and an expiry; here it is in memory, like the rest.
 */
@Repository
public class IdempotencyRepository {

    private final Map<String, IdempotencyRecord> records = new ConcurrentHashMap<>();

    public Optional<IdempotencyRecord> findByKey(String key) { return Optional.ofNullable(records.get(key)); }

    /**
     * Stores the record for a key that has not been used. The service checks the key under its lock
     * first, so a collision here means that invariant was broken: fail loudly rather than hide an
     * extra booking behind someone else's record.
     */
    public IdempotencyRecord insert(IdempotencyRecord record) {
        IdempotencyRecord existing = records.putIfAbsent(record.key(), record);
        if (existing != null) {
            throw new IllegalStateException("Idempotency-Key stored twice; booking lock invariant broken");
        }
        return record;
    }
}
