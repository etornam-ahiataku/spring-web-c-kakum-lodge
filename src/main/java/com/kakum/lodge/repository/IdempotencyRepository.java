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

    /** Stores the record only if the key is new; returns the record that ends up stored. */
    public IdempotencyRecord saveIfAbsent(IdempotencyRecord record) {
        IdempotencyRecord existing = records.putIfAbsent(record.key(), record);
        return existing != null ? existing : record;
    }
}
