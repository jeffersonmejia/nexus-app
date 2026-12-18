package ec.edu.espe.pa.nexus.assistant;

import ec.edu.espe.pa.nexus.entity.UserAccount;
import ec.edu.espe.pa.nexus.repository.UserRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AssistantPersistenceService {
    private final AssistantMessageRepository repository;
    private final UserRepository users;

    public AssistantPersistenceService(AssistantMessageRepository repository, UserRepository users) {
        this.repository = repository;
        this.users = users;
    }

    @Transactional(timeoutString = "${nexus.assistant.db-timeout-seconds:10}")
    @CacheEvict(value = "assistantHistory", allEntries = true)
    public AssistantMessageResponse saveMessage(UUID messageId, Long ownerId, String question, String answer,
                                                AssistantResponseSource source) {
        return repository.findById(messageId)
                .map(this::toResponse)
                .orElseGet(() -> {
                    String safeQuestion = question.length() > 4_000 ? question.substring(0, 4_000) : question;
                    String safeAnswer = answer.length() > 16_000 ? answer.substring(0, 16_000) : answer;
                    UserAccount owner = users.getReferenceById(ownerId);
                    AssistantMessageEntity saved = repository.saveAndFlush(
                            new AssistantMessageEntity(messageId, owner, safeQuestion, safeAnswer, source));
                    return toResponse(saved);
                });
    }

    public AssistantMessageResponse toResponse(AssistantMessageEntity message) {
        AssistantResponseSource source = message.getResponseSource() != null
                ? message.getResponseSource()
                : AssistantResponseSource.AI;
        return new AssistantMessageResponse(
                message.getId(),
                message.getQuestion(),
                message.getAnswer(),
                source,
                source == AssistantResponseSource.FALLBACK,
                message.getCreatedAt());
    }
}
