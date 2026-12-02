package com.example.demo.repository;

import com.example.demo.model.Batch;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class InMemoryBatchRepository implements BatchRepository {

    private final Map<Long, Batch> inMemory = new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong(1);

    @Override
    public Batch save(Batch batch) {
        if (batch.getId() == null) {
            batch.setId(idGenerator.getAndIncrement());
        }
        inMemory.put(batch.getId(), batch);
        return batch;
    }

    @Override
    public Batch findById(Long id) {
        return inMemory.get(id);
    }

    @Override
    public Collection<Batch> findAll() {
        return inMemory.values();
    }
}
