package ec.edu.espe.pa.nexus.repository;

import ec.edu.espe.pa.nexus.entity.WorkspaceProject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProjectRepository extends JpaRepository<WorkspaceProject, Long> {
    Page<WorkspaceProject> findAllByOwnerId(Long ownerId, Pageable pageable);
    Optional<WorkspaceProject> findByIdAndOwnerId(Long id, Long ownerId);
}
