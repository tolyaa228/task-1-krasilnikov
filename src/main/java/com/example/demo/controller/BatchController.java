package com.example.demo.controller;

import com.example.demo.dto.BatchResponse;
import com.example.demo.dto.CreateBatchRequest;
import com.example.demo.scheduler.ExpirationScheduler;
import com.example.demo.service.WarehouseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/batches")
public class BatchController {

    private final WarehouseService service;
    private final ExpirationScheduler scheduler;

    public BatchController(WarehouseService service, ExpirationScheduler scheduler) {
        this.service = service;
        this.scheduler = scheduler;
    }

    @PostMapping
    public ResponseEntity<BatchResponse> createBatch(@RequestBody CreateBatchRequest request) {
        BatchResponse created = service.addBatch(
                request.productName(),
                request.quantity(),
                request.ttlSeconds()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    public BatchResponse getBatch(@PathVariable Long id) {
        return service.getBatch(id);
    }

    @GetMapping
    public List<BatchResponse> getActiveBatches(@RequestParam(required = false) String productName) {
        return service.getActiveBatches(productName);
    }

    @PostMapping("/{id}/sell")
    public BatchResponse sell(@PathVariable Long id, @RequestParam int quantity) {
        return service.sell(id, quantity);
    }

    @PostMapping("/expire-check")
    public Map<String, Integer> expireCheck() {
        return Map.of("expiredCount", scheduler.expireOutdated());
    }
}
