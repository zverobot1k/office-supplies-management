package com.office.supplies.controller;

/* REST flow: Общий фасад экспорта: принимает параметры от REST/другого UI и передаёт ExportService. */

import com.office.supplies.model.RequestFilter;
import com.office.supplies.service.ExportService;

import java.nio.file.Path;

public final class ExportController {

    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    public Path exportRequests(RequestFilter filter) {
        return exportService.exportRequests(filter);
    }
}
