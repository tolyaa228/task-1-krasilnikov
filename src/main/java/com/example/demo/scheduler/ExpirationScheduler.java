package com.example.demo.scheduler;

import com.example.demo.service.WarehouseService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ExpirationScheduler {

    private final WarehouseService warehouseService;

    public ExpirationScheduler(WarehouseService warehouseService) {
        this.warehouseService = warehouseService;
    }

    @Scheduled(fixedDelay = 5000)
    public int expireOutdated() {
        return warehouseService.expireOutdated();
    }
}
