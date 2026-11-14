package com.office.supplies.controller;

import com.office.supplies.service.SeedDataService;

/**
 * Контроллер административного сценария заполнения демонстрационными данными.
 */
public final class SeedController {

    private final SeedDataService seedDataService;

    public SeedController(SeedDataService seedDataService) {
        this.seedDataService = seedDataService;
    }

    public SeedDataService.SeedResult seed() {
        return seedDataService.seed();
    }
}
