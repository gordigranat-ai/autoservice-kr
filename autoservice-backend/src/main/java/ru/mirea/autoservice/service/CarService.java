package ru.mirea.autoservice.service;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.autoservice.domain.Car;
import ru.mirea.autoservice.dto.CarDtos.CarRequest;
import ru.mirea.autoservice.dto.CarDtos.CarResponse;
import ru.mirea.autoservice.error.BadRequestException;
import ru.mirea.autoservice.error.ConflictException;
import ru.mirea.autoservice.error.NotFoundException;
import ru.mirea.autoservice.filter.CarFilter;
import ru.mirea.autoservice.filter.CarSpecifications;
import ru.mirea.autoservice.repository.CarRepository;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;


@Service
public class CarService {
    private final CarRepository cars;
    private final AuditService audit;

    public CarService(CarRepository cars, AuditService audit) {
        this.cars = cars;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<CarResponse> list(boolean activeOnly) {
        return list(new CarFilter(null, activeOnly ? Boolean.TRUE : null, null, null));
    }

    @Transactional(readOnly = true)
    public List<CarResponse> list(CarFilter filter) {
        return cars.findAll(CarSpecifications.from(filter), Sort.by("plate")).stream()
                .map(CarService::toResponse).toList();
    }

    @Transactional
    public CarResponse create(CarRequest request) {
        String plate = normalizePlate(request.plate());
        if (cars.existsByPlateIgnoreCase(plate)) throw new ConflictException("Автомобиль с таким госномером уже существует");
        Car car = new Car(UUID.randomUUID(), plate, normalizeRequired(request.model()), request.year());
        if (request.active() != null) car.setActive(request.active());
        cars.saveAndFlush(car);
        audit.record("CAR_CREATED", "CAR", car.getId(), "Создан автомобиль " + plate, Map.of());
        return toResponse(car);
    }

    @Transactional
    public CarResponse update(UUID id, CarRequest request) {
        Car car = require(id);
        if (request.version() == null || request.version() != car.getVersion())
            throw new ConflictException("Автомобиль уже изменён. Обновите список");
        String plate = normalizePlate(request.plate());
        cars.findByPlateIgnoreCase(plate).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
            throw new ConflictException("Автомобиль с таким госномером уже существует");
        });
        car.setPlate(plate);
        car.setModel(normalizeRequired(request.model()));
        car.setYear(request.year());
        if (request.active() != null) car.setActive(request.active());
        cars.saveAndFlush(car);
        audit.record("CAR_UPDATED", "CAR", id, "Изменён автомобиль " + plate, Map.of());
        return toResponse(car);
    }

    @Transactional
    public CarResponse setActive(UUID id, boolean active, long version) {
        Car car = require(id);
        if (version != car.getVersion()) throw new ConflictException("Автомобиль уже изменён. Обновите список");
        car.setActive(active);
        cars.saveAndFlush(car);
        audit.record(active ? "CAR_ACTIVATED" : "CAR_DEACTIVATED", "CAR", id,
                (active ? "Активирован" : "Деактивирован") + " автомобиль " + car.getPlate(), Map.of());
        return toResponse(car);
    }

    private Car require(UUID id) {
        return cars.findById(id).orElseThrow(() -> new NotFoundException("Автомобиль не найден"));
    }

    private static CarResponse toResponse(Car car) {
        return new CarResponse(car.getId(), car.getPlate(), car.getModel(), car.getYear(),
                car.isActive(), car.getCreatedAt(), car.getUpdatedAt(), car.getVersion());
    }

    private static String normalizePlate(String value) {
        if (value == null || value.isBlank()) throw new BadRequestException("Госномер обязателен");
        return value.trim().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    private static String normalizeRequired(String value) {
        if (value == null || value.isBlank()) throw new BadRequestException("Модель автомобиля обязательна");
        return value.trim().replaceAll("\\s+", " ");
    }
}
