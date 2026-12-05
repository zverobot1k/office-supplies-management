package com.office.supplies.service;

/* REST flow: Контракт формирования экспорта между ExportController и конкретным сервисом формирования файла. */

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
