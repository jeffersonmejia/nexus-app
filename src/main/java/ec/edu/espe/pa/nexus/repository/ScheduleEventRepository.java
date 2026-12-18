package ec.edu.espe.pa.nexus.repository;

import ec.edu.espe.pa.nexus.entity.ScheduleEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ScheduleEventRepository extends JpaRepository<ScheduleEvent, Long> {
    Page<ScheduleEvent> findAllByOwnerId(Long ownerId, Pageable pageable);
    Optional<ScheduleEvent> findByIdAndOwnerId(Long id, Long ownerId);
}
