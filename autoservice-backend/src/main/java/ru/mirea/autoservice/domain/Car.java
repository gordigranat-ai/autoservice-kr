package ru.mirea.autoservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;


@Entity
@Table(name = "car")
public class Car extends AuditedVersionedEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String plate;

    @Column(nullable = false, length = 200)
    private String model;

    @Column(name = "production_year")
    private Integer year;

    @Column(nullable = false)
    private boolean active = true;

    protected Car() {
    }

    public Car(UUID id, String plate, String model, Integer year) {
        this.id = id;
        this.plate = plate;
        this.model = model;
        this.year = year;
    }

    public UUID getId() { return id; }
    public String getPlate() { return plate; }
    public void setPlate(String plate) { this.plate = plate; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public Integer getYear() { return year; }
    public void setYear(Integer year) { this.year = year; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
