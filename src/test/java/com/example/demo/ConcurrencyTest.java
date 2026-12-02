package com.example.demo;

import com.example.demo.dto.BatchResponse;
import com.example.demo.exception.ConflictException;
import com.example.demo.model.BatchStatus;
import com.example.demo.repository.InMemoryBatchRepository;
import com.example.demo.scheduler.ExpirationScheduler;
import com.example.demo.service.WarehouseService;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConcurrencyTest {

    @Test
    void concurrentSellShouldPreserveInvariants() throws InterruptedException {
        WarehouseService service = new WarehouseService(new InMemoryBatchRepository());
        int initialQuantity = 1000;
        Long batchId = service.addBatch("Milk", initialQuantity).id();

        int threads = 50;
        int opsPerThread = 100;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        AtomicInteger successfulSells = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < opsPerThread; j++) {
                        try {
                            service.sell(batchId, 1);
                            successfulSells.incrementAndGet();
                        } catch (ConflictException e) {
                            conflictCount.incrementAndGet();
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertTrue(doneLatch.await(30, TimeUnit.SECONDS));
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

        BatchResponse finalBatch = service.getBatch(batchId);
        int finalQuantity = finalBatch.quantity();

        System.out.printf(
                "ConcurrencyTest result: successfulSells=%d, conflictCount=%d, finalQuantity=%d, status=%d%n",
                successfulSells.get(), conflictCount.get(), finalQuantity, finalBatch.status()
        );

        assertEquals(initialQuantity, successfulSells.get() + finalQuantity);
        assertEquals(initialQuantity, successfulSells.get());
        assertEquals(threads * opsPerThread - initialQuantity, conflictCount.get());
        assertTrue(finalQuantity >= 0);
        assertEquals(BatchStatus.SOLD_OUT.value(), finalBatch.status());
    }

    @Test
    void concurrentSellAndExpireCheckShouldPreserveInvariants() throws InterruptedException {
        WarehouseService service = new WarehouseService(new InMemoryBatchRepository());
        ExpirationScheduler scheduler = new ExpirationScheduler(service);

        int initialQuantity = 1000;
        int sellThreads = 20;
        int expireThreads = 5;
        int totalThreads = sellThreads + expireThreads;

        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch readyLatch = new CountDownLatch(totalThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalThreads);

        AtomicInteger successfulSells = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();
        AtomicReference<Long> batchIdRef = new AtomicReference<>();

        for (int i = 0; i < sellThreads; i++) {
            pool.submit(() -> {
                try {
                    readyLatch.countDown();
                    startLatch.await();
                    Long id = batchIdRef.get();
                    for (int j = 0; j < 80; j++) {
                        try {
                            service.sell(id, 1);
                            successfulSells.incrementAndGet();
                        } catch (ConflictException e) {
                            conflictCount.incrementAndGet();
                        }
                        Thread.sleep(2);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        for (int i = 0; i < expireThreads; i++) {
            pool.submit(() -> {
                try {
                    readyLatch.countDown();
                    startLatch.await();
                    for (int j = 0; j < 40; j++) {
                        scheduler.expireOutdated();
                        Thread.sleep(5);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        assertTrue(readyLatch.await(10, TimeUnit.SECONDS));
        Long batchId = service.addBatch("Yogurt", initialQuantity, Duration.ofMillis(120)).id();
        batchIdRef.set(batchId);
        startLatch.countDown();
        assertTrue(doneLatch.await(30, TimeUnit.SECONDS));
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

        scheduler.expireOutdated();

        BatchResponse finalBatch = service.getBatch(batchId);
        int finalQuantity = finalBatch.quantity();
        int expiredQuantity = service.getExpiredQuantity(batchId);

        System.out.printf(
                "Sell+Expire result: successfulSells=%d, conflictCount=%d, finalQuantity=%d, expiredQuantity=%d, status=%d%n",
                successfulSells.get(), conflictCount.get(), finalQuantity, expiredQuantity, finalBatch.status()
        );

        assertTrue(finalQuantity >= 0);
        if (finalBatch.status() == BatchStatus.EXPIRED.value()) {
            assertEquals(0, finalQuantity);
        }
        assertEquals(initialQuantity, successfulSells.get() + finalQuantity + expiredQuantity);
    }
}
