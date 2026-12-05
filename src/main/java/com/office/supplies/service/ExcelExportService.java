package com.office.supplies.service;

/* REST flow: Реализация ExportService: получает данные через репозиторий и формирует файл для ExportController/REST-ответа. */

import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.ExportException;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.repository.SupplyRequestRepository;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

public final class ExcelExportService implements ExportService {

    private static final String[] REQUEST_HEADERS = {
            "№", "Дата", "Сотрудник", "Отдел", "Статус", "Позиций", "Сумма, ₽", "Комментарий"
    };
    private static final String[] ITEM_HEADERS = {
            "№ заявки", "Позиция", "Категория", "Кол-во", "Ед.", "Цена, ₽", "Сумма, ₽"
    };
    private static final DateTimeFormatter FILE_TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final SupplyRequestRepository requestRepository;
    private final Path exportDirectory;
    private final Clock clock;

    public ExcelExportService(SupplyRequestRepository requestRepository, Path exportDirectory) {
        this(requestRepository, exportDirectory, Clock.systemDefaultZone());
    }

    public ExcelExportService(SupplyRequestRepository requestRepository, Path exportDirectory, Clock clock) {
        this.requestRepository = requestRepository;
        this.exportDirectory = Objects.requireNonNull(exportDirectory);
        this.clock = clock;
    }

    @Override
    public Path exportRequests(RequestFilter filter) {
        List<RequestSummary> summaries = requestRepository.findAll(filter);
        if (summaries.isEmpty()) {
            throw new BusinessException("Нет заявок для экспорта: измените фильтр или добавьте данные.");
        }

        try {
            Files.createDirectories(exportDirectory);
        } catch (IOException e) {
            throw new ExportException("Не удалось создать каталог экспорта: " + exportDirectory, e);
        }

        String fileName = "requests-" + LocalDateTime.now(clock).format(FILE_TIMESTAMP) + ".xlsx";
        Path target = exportDirectory.resolve(fileName);

        try (Workbook workbook = new XSSFWorkbook();
             OutputStream output = Files.newOutputStream(target)) {
            Styles styles = new Styles(workbook);
            writeRequestsSheet(workbook, summaries, styles);
            writeItemsSheet(workbook, summaries, styles);
            workbook.write(output);
        } catch (IOException e) {
            throw new ExportException("Не удалось записать Excel-файл: " + target, e);
        }
        return target;
    }

    private void writeRequestsSheet(Workbook workbook, List<RequestSummary> summaries, Styles styles) {
        Sheet sheet = workbook.createSheet("Заявки");
        Row header = sheet.createRow(0);
        header.setHeightInPoints(30);
        for (int i = 0; i < REQUEST_HEADERS.length; i++) {
            Cell cell = header.createCell(i);
            cell.setCellValue(REQUEST_HEADERS[i]);
            cell.setCellStyle(styles.header());
        }

        int rowIndex = 1;
        BigDecimal total = BigDecimal.ZERO;
        for (RequestSummary summary : summaries) {
            Row row = sheet.createRow(rowIndex++);
            setNumber(row, 0, summary.id(), styles.integer());
            setDate(row, 1, summary.requestDate(), styles.date());
            setText(row, 2, summary.employeeName(), styles.text());
            setText(row, 3, summary.employeeDepartment(), styles.text());
            setText(row, 4, summary.status().displayName(), styles.text());
            setNumber(row, 5, summary.itemCount(), styles.integer());
            setMoney(row, 6, summary.total(), styles.money());
            setText(row, 7, summary.comment(), styles.text());
            total = total.add(summary.total());
        }

        Row totalRow = sheet.createRow(rowIndex);
        setText(totalRow, 0, "Итого", styles.totalText());
        for (int i = 1; i < REQUEST_HEADERS.length; i++) {
            setText(totalRow, i, null, styles.totalText());
        }
        setMoney(totalRow, 6, total.setScale(2, RoundingMode.HALF_UP), styles.totalMoney());

        sheet.setAutoFilter(new CellRangeAddress(0, Math.max(0, rowIndex - 1),
                0, REQUEST_HEADERS.length - 1));
        sheet.createFreezePane(0, 1);
        setWidths(sheet, new int[]{8, 12, 32, 25, 16, 10, 14, 42});
        sheet.getFooter().setRight("Сформировано системой Office Supplies Management");
    }

    private void writeItemsSheet(Workbook workbook, List<RequestSummary> summaries, Styles styles) {
        Sheet sheet = workbook.createSheet("Позиции");
        Row header = sheet.createRow(0);
        header.setHeightInPoints(30);
        for (int i = 0; i < ITEM_HEADERS.length; i++) {
            Cell cell = header.createCell(i);
            cell.setCellValue(ITEM_HEADERS[i]);
            cell.setCellStyle(styles.header());
        }

        int rowIndex = 1;
        BigDecimal total = BigDecimal.ZERO;
        for (RequestSummary summary : summaries) {
            SupplyRequest request = requestRepository.findById(summary.id()).orElse(null);
            if (request == null) {
                continue;
            }
            for (SupplyItem item : request.items()) {
                Row row = sheet.createRow(rowIndex++);
                setNumber(row, 0, summary.id(), styles.integer());
                setText(row, 1, item.name(), styles.text());
                setText(row, 2, item.category(), styles.text());
                setNumber(row, 3, item.quantity(), styles.integer());
                setText(row, 4, item.unit(), styles.text());
                setMoney(row, 5, item.unitPrice(), styles.money());
                setMoney(row, 6, item.lineTotal(), styles.money());
                total = total.add(item.lineTotal());
            }
        }

        Row totalRow = sheet.createRow(rowIndex);
        setText(totalRow, 0, "Итого", styles.totalText());
        for (int i = 1; i < ITEM_HEADERS.length; i++) {
            setText(totalRow, i, null, styles.totalText());
        }
        setMoney(totalRow, 6, total.setScale(2, RoundingMode.HALF_UP), styles.totalMoney());

        sheet.setAutoFilter(new CellRangeAddress(0, Math.max(0, rowIndex - 1),
                0, ITEM_HEADERS.length - 1));
        sheet.createFreezePane(0, 1);
        setWidths(sheet, new int[]{10, 40, 28, 10, 8, 14, 14});
    }

    private static void setWidths(Sheet sheet, int[] widths) {
        for (int i = 0; i < widths.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
        }
    }

    private static void setText(Row row, int column, String value, CellStyle style) {
        Cell cell = row.createCell(column);
        if (value != null) {
            cell.setCellValue(value);
        }
        cell.setCellStyle(style);
    }

    private static void setNumber(Row row, int column, long value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private static void setMoney(Row row, int column, BigDecimal value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value.doubleValue());
        cell.setCellStyle(style);
    }

    private static void setDate(Row row, int column, java.time.LocalDate value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private record Styles(
            CellStyle header,
            CellStyle text,
            CellStyle integer,
            CellStyle money,
            CellStyle date,
            CellStyle totalText,
            CellStyle totalMoney
    ) {
        private Styles(Workbook workbook) {
            this(createHeader(workbook), createText(workbook), createInteger(workbook),
                    createMoney(workbook, false), createDate(workbook),
                    createTotalText(workbook), createMoney(workbook, true));
        }

        private static CellStyle base(Workbook workbook) {
            CellStyle style = workbook.createCellStyle();
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
            style.setVerticalAlignment(VerticalAlignment.CENTER);
            return style;
        }

        private static CellStyle createHeader(Workbook workbook) {
            CellStyle style = base(workbook);
            style.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            style.setAlignment(HorizontalAlignment.CENTER);
            style.setWrapText(true);
            Font font = workbook.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            style.setFont(font);
            return style;
        }

        private static CellStyle createText(Workbook workbook) {
            CellStyle style = base(workbook);
            style.setWrapText(true);
            return style;
        }

        private static CellStyle createInteger(Workbook workbook) {
            CellStyle style = base(workbook);
            style.setAlignment(HorizontalAlignment.CENTER);
            return style;
        }

        private static CellStyle createMoney(Workbook workbook, boolean bold) {
            CellStyle style = base(workbook);
            style.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            style.setAlignment(HorizontalAlignment.RIGHT);
            if (bold) {
                Font font = workbook.createFont();
                font.setBold(true);
                style.setFont(font);
            }
            return style;
        }

        private static CellStyle createDate(Workbook workbook) {
            CellStyle style = base(workbook);
            style.setDataFormat(workbook.createDataFormat().getFormat("dd.mm.yyyy"));
            style.setAlignment(HorizontalAlignment.CENTER);
            return style;
        }

        private static CellStyle createTotalText(Workbook workbook) {
            CellStyle style = base(workbook);
            style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            Font font = workbook.createFont();
            font.setBold(true);
            style.setFont(font);
            return style;
        }
    }
}
