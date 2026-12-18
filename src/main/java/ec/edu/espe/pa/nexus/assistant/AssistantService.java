package ec.edu.espe.pa.nexus.assistant;

import ec.edu.espe.pa.nexus.dto.WorkspaceDtos.PageResponse;
import ec.edu.espe.pa.nexus.security.CurrentUser;
import ec.edu.espe.pa.nexus.service.PaginationValidator;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.UUID;

@Service
public class AssistantService {
    private static final Sort HISTORY_SORT = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));

    private final AssistantMessageRepository repository;
    private final AssistantPersistenceService persistenceService;
    private final OpenRouterClient openRouterClient;
    private final CurrentUser currentUser;

    public AssistantService(AssistantMessageRepository repository,
                            AssistantPersistenceService persistenceService,
                            OpenRouterClient openRouterClient,
                            CurrentUser currentUser) {
        this.repository = repository;
        this.persistenceService = persistenceService;
        this.openRouterClient = openRouterClient;
        this.currentUser = currentUser;
    }

    public Mono<AssistantMessageResponse> ask(String question, String context) {
        Long ownerId = currentUser.id();
        UUID messageId = UUID.randomUUID();

        return openRouterClient.answer(question, context)
                .map(answer -> new GeneratedAnswer(answer, AssistantResponseSource.AI))
                .onErrorResume(OpenRouterException.class, exception ->
                        Mono.just(new GeneratedAnswer(buildFallbackAnswer(exception), AssistantResponseSource.FALLBACK)))
                .flatMap(generated -> Mono.fromCallable(() ->
                                persistenceService.saveMessage(
                                        messageId, ownerId, question, generated.answer(), generated.source()))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    @Transactional(readOnly = true)
    @Cacheable(
            value = "assistantHistory",
            key = "#root.target.currentOwnerId() + ':' + #page + ':' + #size",
            condition = "#page >= 0 && #size > 0 && #size <= 100"
    )
    public PageResponse<AssistantMessageResponse> history(int page, int size) {
        Pageable pageable = PaginationValidator.of(page, size, HISTORY_SORT);
        return PageResponse.from(
                repository.findAllByOwnerId(currentUser.id(), pageable).map(persistenceService::toResponse));
    }

    public Long currentOwnerId() {
        return currentUser.id();
    }

    private String buildFallbackAnswer(Throwable exception) {
        return "No pude contactar al asistente de IA en este momento. " + exception.getMessage()
                + "\n\nMientras tanto puedo ayudarte a organizar tu estudio: divide la pregunta en pasos, "
                + "revisa tus apuntes y crea un plan con bloques de 25 minutos.";
    }

    private record GeneratedAnswer(String answer, AssistantResponseSource source) {}
}
