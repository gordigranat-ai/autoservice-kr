package ru.mirea.autoservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.autoservice.domain.OrderNote;

import java.util.List;
import java.util.UUID;


public interface OrderNoteRepository extends JpaRepository<OrderNote, UUID> {
    List<OrderNote> findByOrderIdOrderByPinnedDescCreatedAtDesc(UUID orderId);
}
