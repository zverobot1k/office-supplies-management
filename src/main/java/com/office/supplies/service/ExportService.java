package com.office.supplies.service;

import com.office.supplies.model.RequestFilter;

import java.nio.file.Path;

public interface ExportService {

    /**
     * Экспортирует заявки, подходящие под фильтр, в XLSX-файл.
     *
     * @return путь к созданному файлу
     */
    Path exportRequests(RequestFilter filter);
}
