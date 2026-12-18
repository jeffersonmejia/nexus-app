package ec.edu.espe.pa.nexus.repository;

import ec.edu.espe.pa.nexus.entity.WorkspaceDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DocumentRepository extends JpaRepository<WorkspaceDocument, Long> {
    Page<WorkspaceDocument> findAllByOwnerId(Long ownerId, Pageable pageable);
    Optional<WorkspaceDocument> findByIdAndOwnerId(Long id, Long ownerId);
}
