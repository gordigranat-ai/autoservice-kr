package ru.mirea.autoservice.service;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.mirea.autoservice.config.AppProperties;
import ru.mirea.autoservice.domain.Car;
import ru.mirea.autoservice.domain.OrderStatus;
import ru.mirea.autoservice.domain.RepairOrder;
import ru.mirea.autoservice.domain.UserAccount;
import ru.mirea.autoservice.dto.ImportDtos.ImportMode;
import ru.mirea.autoservice.dto.ImportDtos.ImportPreview;
import ru.mirea.autoservice.dto.ImportDtos.ImportResult;
import ru.mirea.autoservice.dto.ImportDtos.RowIssue;
import ru.mirea.autoservice.dto.OrderDtos.OrderRequest;
import ru.mirea.autoservice.dto.OrderDtos.OrderResponse;
import ru.mirea.autoservice.error.BadRequestException;
import ru.mirea.autoservice.filter.OrderSpecifications;
import ru.mirea.autoservice.filter.SmartFilterParser;
import ru.mirea.autoservice.repository.CarRepository;
import ru.mirea.autoservice.repository.RepairOrderRepository;
import ru.mirea.autoservice.security.CurrentUserService;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;







@Service
public class CsvOrderService {
    private static final String[] HEADERS = {
            "externalId", "description", "clientName", "clientPhone", "carPlate",
            "mechanicName", "status", "cost", "urgent", "tags"
    };

    private final RepairOrderRepository orders;
    private final CarRepository cars;
    private final RepairOrderService orderService;
    private final CurrentUserService currentUser;
    private final SmartFilterParser parser;
    private final RepairOrderMapper mapper;
    private final Validator validator;
    private final AppProperties properties;
    private final AuditService audit;

    public CsvOrderService(RepairOrderRepository orders, CarRepository cars,
                           RepairOrderService orderService, CurrentUserService currentUser,
                           SmartFilterParser parser, RepairOrderMapper mapper, Validator validator,
                           AppProperties properties, AuditService audit) {
        this.orders = orders;
        this.cars = cars;
        this.orderService = orderService;
        this.currentUser = currentUser;
        this.parser = parser;
        this.mapper = mapper;
        this.validator = validator;
        this.properties = properties;
        this.audit = audit;
    }

    
    @Transactional(readOnly = true)
    public ImportPreview preview(MultipartFile file, ImportMode mode) {
        ParsedFile parsed = parse(file, mode == null ? ImportMode.CREATE_ONLY : mode);
        return new ImportPreview(parsed.totalRows(), parsed.rows().size(), parsed.issues().size(), parsed.issues());
    }

    
    @Transactional
    public ImportResult apply(MultipartFile file, ImportMode mode) {
        ImportMode effectiveMode = mode == null ? ImportMode.CREATE_ONLY : mode;
        ParsedFile parsed = parse(file, effectiveMode);
        UserAccount actor = currentUser.requireEntity();
        int created = 0;
        int updated = 0;
        int skipped = parsed.issues().size();
        List<RowIssue> runtimeIssues = new ArrayList<>(parsed.issues());

        for (ParsedRow row : parsed.rows()) {
            try {
                RepairOrder existing = orders.findByExternalIdIgnoreCase(row.request().externalId()).orElse(null);
                if (existing != null && effectiveMode == ImportMode.CREATE_ONLY) {
                    runtimeIssues.add(new RowIssue(row.rowNumber(), "externalId", "Запись уже существует"));
                    skipped++;
                    continue;
                }
                orderService.upsertFromImport(existing, row.request(), actor);
                if (existing == null) created++; else updated++;
            } catch (RuntimeException ex) {
                runtimeIssues.add(new RowIssue(row.rowNumber(), "row", safeMessage(ex)));
                skipped++;
            }
        }
        audit.record("ORDER_CSV_IMPORTED", "REPAIR_ORDER", null, "Импортирован CSV с заказ-нарядами",
                Map.of("created", created, "updated", updated, "skipped", skipped, "mode", effectiveMode.name()));
        return new ImportResult(parsed.totalRows(), created, updated, skipped, List.copyOf(runtimeIssues));
    }

    
    @Transactional(readOnly = true)
    public void export(String query, OutputStream output) throws IOException {
        output.write("\ufeff".getBytes(StandardCharsets.UTF_8));
        try (Writer writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT.builder().setHeader(HEADERS).get())) {
            int page = 0;
            while (true) {
                var result = orders.findAll(OrderSpecifications.from(parser.parse(query)),
                        PageRequest.of(page, 500, Sort.by("externalId").ascending()));
                for (RepairOrder order : result.getContent()) {
                    OrderResponse dto = mapper.toResponse(order);
                    printer.printRecord(
                            safeCell(dto.externalId()), safeCell(dto.description()),
                            safeCell(dto.clientName()), safeCell(dto.clientPhone()),
                            safeCell(dto.carPlate()), safeCell(dto.mechanicName()),
                            dto.status(), dto.cost(), dto.urgent(), safeCell(String.join("|", dto.tags())));
                }
                if (result.isLast()) break;
                page++;
            }
            printer.flush();
        }
        audit.record("ORDER_CSV_EXPORTED", "REPAIR_ORDER", null,
                "Экспортирована выборка заказ-нарядов", Map.of("query", query == null ? "" : query));
    }

    private ParsedFile parse(MultipartFile file, ImportMode mode) {
        if (file == null || file.isEmpty()) throw new BadRequestException("Выберите непустой CSV-файл");
        List<ParsedRow> validRows = new ArrayList<>();
        List<RowIssue> issues = new ArrayList<>();
        Set<String> externalIdsInFile = new LinkedHashSet<>();
        int total = 0;

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .get();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser csv = CSVParser.parse(skipBom(reader), format)) {
            validateHeaders(csv.getHeaderMap());
            for (CSVRecord record : csv) {
                total++;
                long rowNumber = record.getRecordNumber() + 1;
                if (total > properties.importLimits().maxRows()) {
                    throw new BadRequestException("CSV содержит больше " + properties.importLimits().maxRows() + " строк");
                }
                try {
                    ParsedRow row = toRow(record, rowNumber);
                    Set<ConstraintViolation<OrderRequest>> violations = validator.validate(row.request());
                    if (!violations.isEmpty()) {
                        for (ConstraintViolation<OrderRequest> violation : violations) {
                            issues.add(new RowIssue(rowNumber, violation.getPropertyPath().toString(), violation.getMessage()));
                        }
                        continue;
                    }
                    String key = row.request().externalId().toLowerCase(Locale.ROOT);
                    if (!externalIdsInFile.add(key)) {
                        issues.add(new RowIssue(rowNumber, "externalId", "Дубликат externalId внутри файла"));
                        continue;
                    }
                    if (mode == ImportMode.CREATE_ONLY && orders.existsByExternalIdIgnoreCase(row.request().externalId())) {
                        issues.add(new RowIssue(rowNumber, "externalId", "Запись уже существует"));
                        continue;
                    }
                    validRows.add(row);
                } catch (RuntimeException ex) {
                    issues.add(new RowIssue(rowNumber, "row", safeMessage(ex)));
                }
            }
        } catch (IOException ex) {
            throw new BadRequestException("Не удалось прочитать CSV в UTF-8");
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Некорректная структура CSV: " + ex.getMessage());
        }
        return new ParsedFile(total, List.copyOf(validRows), List.copyOf(issues));
    }

    private ParsedRow toRow(CSVRecord record, long rowNumber) {
        String externalId = required(record, "externalId");
        String carPlate = nullable(record, "carPlate");
        Car car = carPlate == null ? null : cars.findByPlateIgnoreCase(carPlate)
                .orElseThrow(() -> new BadRequestException("Автомобиль не найден: " + carPlate));
        if (car != null && !car.isActive()) throw new BadRequestException("Автомобиль неактивен: " + carPlate);

        OrderRequest request = new OrderRequest(
                externalId,
                required(record, "description"),
                required(record, "clientName"),
                nullable(record, "clientPhone"),
                car == null ? null : car.getId(),
                required(record, "mechanicName"),
                parseStatus(required(record, "status")),
                parseCost(nullable(record, "cost")),
                parseBoolean(nullable(record, "urgent")),
                parseTags(nullable(record, "tags")),
                null);
        return new ParsedRow(rowNumber, request);
    }

    private static Reader skipBom(BufferedReader reader) throws IOException {
        reader.mark(1);
        if (reader.read() != '\uFEFF') reader.reset();
        return reader;
    }

    private static void validateHeaders(Map<String, Integer> actual) {
        for (String header : HEADERS) {
            if (!actual.containsKey(header)) throw new BadRequestException("Отсутствует колонка: " + header);
        }
    }

    private static String required(CSVRecord record, String field) {
        String value = nullable(record, field);
        if (value == null) throw new BadRequestException("Не заполнено поле " + field);
        return value;
    }

    private static String nullable(CSVRecord record, String field) {
        String value = record.get(field);
        if (value == null) return null;
        value = value.replace("\ufeff", "").trim();
        return value.isEmpty() ? null : value;
    }

    private static BigDecimal parseCost(String value) {
        if (value == null) return BigDecimal.ZERO;
        try {
            return new BigDecimal(value.replace(" ", "").replace(',', '.'));
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Некорректная стоимость");
        }
    }

    private static boolean parseBoolean(String value) {
        if (value == null) return false;
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "true", "1", "yes", "да" -> true;
            case "false", "0", "no", "нет" -> false;
            default -> throw new BadRequestException("urgent принимает true/false или да/нет");
        };
    }

    private static OrderStatus parseStatus(String value) {
        String normalized = value.toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "new", "новый" -> OrderStatus.NEW;
            case "in_progress", "в_работе" -> OrderStatus.IN_PROGRESS;
            case "done", "выполнен", "готов" -> OrderStatus.DONE;
            case "cancelled", "canceled", "отменен", "отменён" -> OrderStatus.CANCELLED;
            default -> throw new BadRequestException("Неизвестный status: " + value);
        };
    }

    private static Set<String> parseTags(String value) {
        if (value == null) return Set.of();
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        Arrays.stream(value.split("\\|")).map(String::trim).filter(v -> !v.isEmpty())
                .map(v -> v.toLowerCase(Locale.ROOT)).forEach(tags::add);
        return tags;
    }

    private static String safeCell(Object value) {
        if (value == null) return "";
        String cell = String.valueOf(value);
        if (!cell.isEmpty() && "=+-@\t\r".indexOf(cell.charAt(0)) >= 0) return "'" + cell;
        return cell;
    }

    private static String safeMessage(RuntimeException ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? "Некорректная строка" : message;
    }

    private record ParsedRow(long rowNumber, OrderRequest request) { }
    private record ParsedFile(int totalRows, List<ParsedRow> rows, List<RowIssue> issues) { }
}
