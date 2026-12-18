package ec.edu.espe.pa.nexus.assistant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AssistantMessageRepository extends JpaRepository<AssistantMessageEntity, UUID> {
    Page<AssistantMessageEntity> findAllByOwnerId(Long ownerId, Pageable pageable);
}
