package ru.mirea.autoservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.mirea.autoservice.domain.Car;

import java.util.List;
import java.util.Optional;
import java.util.UUID;


public interface CarRepository extends JpaRepository<Car, UUID>, JpaSpecificationExecutor<Car> {
    Optional<Car> findByPlateIgnoreCase(String plate);
    boolean existsByPlateIgnoreCase(String plate);
    List<Car> findAllByOrderByPlateAsc();
    List<Car> findByActiveTrueOrderByPlateAsc();
}
