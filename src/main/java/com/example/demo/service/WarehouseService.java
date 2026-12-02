package com.example.demo.service;

import com.example.demo.dto.BatchResponse;
import com.example.demo.exception.ConflictException;
import com.example.demo.exception.NotFoundException;
import com.example.demo.model.Batch;
import com.example.demo.model.BatchStatus;
import com.example.demo.repository.BatchRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class WarehouseService {

    private static final Duration DEFAULT_TTL = Duration.ofHours(1);

    private final BatchRepository repo;

    public WarehouseService(BatchRepository repo) {
        this.repo = repo;
    }

    public BatchResponse addBatch(String productName, int quantity) {
        return addBatch(productName, quantity, DEFAULT_TTL);
    }

    public BatchResponse addBatch(String productName, int quantity, Long ttlSeconds) {
        Duration ttl = ttlSeconds == null ? DEFAULT_TTL : Duration.ofSeconds(ttlSeconds);
        return addBatch(productName, quantity, ttl);
    }

    public BatchResponse addBatch(String productName, int quantity, Duration ttl) {
        if (productName == null || productName.isBlank()) {
            throw new IllegalArgumentException("productName must not be blank");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (ttl == null || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be non-negative");
        }
        Instant now = Instant.now();
        Batch batch = new Batch(null, productName, quantity, now, BatchStatus.ACTIVE, now.plus(ttl));
        Batch saved = repo.save(batch);
        synchronized (saved) {
            return BatchResponse.from(saved);
        }
    }

    public BatchResponse getBatch(Long id) {
        Batch batch = findExisting(id);
        synchronized (batch) {
            return BatchResponse.from(batch);
        }
    }

    public List<BatchResponse> getActiveBatches(String productName) {
        List<BatchResponse> result = new ArrayList<>();
        for (Batch batch : repo.findAll()) {
            synchronized (batch) {
                if (batch.getStatus() == BatchStatus.ACTIVE
                        && (productName == null || productName.isBlank() || batch.getProductName().equals(productName))) {
                    result.add(BatchResponse.from(batch));
                }
            }
        }
        return result;
    }

    public BatchResponse sell(Long id, int qty) {
        if (qty <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        Batch b = findExisting(id);
        synchronized (b) {
            if (b.getStatus() != BatchStatus.ACTIVE) {
                throw new ConflictException("Batch is not active");
            }
            if (!Instant.now().isBefore(b.getExpireAt())) {
                throw new ConflictException("Batch is expired");
            }
            if (b.getQuantity() < qty) {
                throw new ConflictException("Not enough quantity");
            }
            b.setQuantity(b.getQuantity() - qty);
            if (b.getQuantity() == 0) {
                b.setStatus(BatchStatus.SOLD_OUT);
            }
            return BatchResponse.from(b);
        }
    }

    public int expireOutdated() {
        int expiredCount = 0;
        for (Batch batch : repo.findAll()) {
            synchronized (batch) {
                Instant now = Instant.now();
                if (batch.getStatus() == BatchStatus.ACTIVE && !now.isBefore(batch.getExpireAt())) {
                    batch.setExpiredQuantity(batch.getExpiredQuantity() + batch.getQuantity());
                    batch.setQuantity(0);
                    batch.setStatus(BatchStatus.EXPIRED);
                    expiredCount++;
                }
            }
        }
        return expiredCount;
    }

    public int getExpiredQuantity(Long id) {
        Batch batch = findExisting(id);
        synchronized (batch) {
            return batch.getExpiredQuantity();
        }
    }

    private Batch findExisting(Long id) {
        Batch batch = repo.findById(id);
        if (batch == null) {
            throw new NotFoundException("Batch not found: " + id);
        }
        return batch;
    }
}
