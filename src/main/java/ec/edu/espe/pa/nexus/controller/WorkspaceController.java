package ec.edu.espe.pa.nexus.controller;

import ec.edu.espe.pa.nexus.dto.WorkspaceDtos.*;
import ec.edu.espe.pa.nexus.service.PaginationValidator;
import ec.edu.espe.pa.nexus.service.WorkspaceService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Controller
@ResponseBody
@RequestMapping("/api")
public class WorkspaceController {
    private final WorkspaceService service;
    public WorkspaceController(WorkspaceService service) { this.service = service; }

    @GetMapping("/tasks")
    public PageResponse<TaskResponse> tasks(@PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return service.tasks(pageable);
    }
    @GetMapping("/tasks/search")
    public PageResponse<TaskResponse> searchTasks(@RequestParam String name,
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return service.searchTasks(name, pageable);
    }
    @GetMapping("/tasks/{id}") public TaskResponse task(@PathVariable Long id) { return service.task(id); }
    @PostMapping("/tasks")
    public ResponseEntity<TaskResponse> createTask(@Valid @RequestBody TaskRequest request) {
        TaskResponse created = service.createTask(request);
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id())).body(created);
    }
    @PutMapping("/tasks/{id}")
    public TaskResponse updateTask(@PathVariable Long id, @Valid @RequestBody TaskRequest request) {
        return service.updateTask(id, request);
    }
    @DeleteMapping("/tasks/{id}")
    public ResponseEntity<Void> deleteTask(@PathVariable Long id) {
        service.deleteTask(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/projects")
    public PageResponse<ProjectResponse> projects(
            @RequestParam(defaultValue = "" + PaginationValidator.DEFAULT_PAGE) int page,
            @RequestParam(defaultValue = "" + PaginationValidator.DEFAULT_SIZE) int size) {
        return service.projects(page, size);
    }
    @GetMapping("/projects/{id}") public ProjectResponse project(@PathVariable Long id) { return service.project(id); }
    @PostMapping("/projects")
    public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody ProjectRequest request) {
        ProjectResponse created = service.createProject(request);
        return ResponseEntity.created(URI.create("/api/projects/" + created.id())).body(created);
    }
    @PutMapping("/projects/{id}")
    public ProjectResponse updateProject(@PathVariable Long id, @Valid @RequestBody ProjectRequest request) {
        return service.updateProject(id, request);
    }
    @DeleteMapping("/projects/{id}")
    public ResponseEntity<Void> deleteProject(@PathVariable Long id) {
        service.deleteProject(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/documents")
    public PageResponse<DocumentResponse> documents(
            @RequestParam(defaultValue = "" + PaginationValidator.DEFAULT_PAGE) int page,
            @RequestParam(defaultValue = "" + PaginationValidator.DEFAULT_SIZE) int size) {
        return service.documents(page, size);
    }
    @GetMapping("/documents/{id}") public DocumentResponse document(@PathVariable Long id) { return service.document(id); }
    @PostMapping("/documents")
    public ResponseEntity<DocumentResponse> createDocument(@Valid @RequestBody DocumentRequest request) {
        DocumentResponse created = service.createDocument(request);
        return ResponseEntity.created(URI.create("/api/documents/" + created.id())).body(created);
    }
    @DeleteMapping("/documents/{id}")
    public ResponseEntity<Void> deleteDocument(@PathVariable Long id) {
        service.deleteDocument(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/schedule")
    public PageResponse<ScheduleEventResponse> schedule(
            @RequestParam(defaultValue = "" + PaginationValidator.DEFAULT_PAGE) int page,
            @RequestParam(defaultValue = "" + PaginationValidator.DEFAULT_SIZE) int size) {
        return service.scheduleEvents(page, size);
    }

    @GetMapping("/schedule/{id}")
    public ScheduleEventResponse scheduleEvent(@PathVariable Long id) {
        return service.scheduleEvent(id);
    }

    @PostMapping("/schedule")
    public ResponseEntity<ScheduleEventResponse> createScheduleEvent(
            @Valid @RequestBody ScheduleEventRequest request) {
        ScheduleEventResponse created = service.createScheduleEvent(request);
        return ResponseEntity.created(URI.create("/api/schedule/" + created.id())).body(created);
    }

    @PutMapping("/schedule/{id}")
    public ScheduleEventResponse updateScheduleEvent(@PathVariable Long id,
                                                      @Valid @RequestBody ScheduleEventRequest request) {
        return service.updateScheduleEvent(id, request);
    }

    @DeleteMapping("/schedule/{id}")
    public ResponseEntity<Void> deleteScheduleEvent(@PathVariable Long id) {
        service.deleteScheduleEvent(id);
        return ResponseEntity.noContent().build();
    }
}
