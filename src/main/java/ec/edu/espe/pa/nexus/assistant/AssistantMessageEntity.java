package ec.edu.espe.pa.nexus.assistant;

import ec.edu.espe.pa.nexus.entity.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "assistant_messages")
public class AssistantMessageEntity {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private UserAccount owner;

    @Column(nullable = false, length = 4_000)
    private String question;

    @Column(nullable = false, length = 16_000)
    private String answer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AssistantResponseSource responseSource = AssistantResponseSource.AI;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected AssistantMessageEntity() {}

    public AssistantMessageEntity(UserAccount owner, String question, String answer) {
        this(UUID.randomUUID(), owner, question, answer, AssistantResponseSource.AI);
    }

    public AssistantMessageEntity(UUID id, UserAccount owner, String question, String answer,
                                  AssistantResponseSource responseSource) {
        this.id = id != null ? id : UUID.randomUUID();
        this.owner = owner;
        this.question = question;
        this.answer = answer;
        this.responseSource = responseSource != null ? responseSource : AssistantResponseSource.AI;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (responseSource == null) {
            responseSource = AssistantResponseSource.AI;
        }
    }

    public UUID getId() { return id; }
    public UserAccount getOwner() { return owner; }
    public String getQuestion() { return question; }
    public String getAnswer() { return answer; }
    public AssistantResponseSource getResponseSource() { return responseSource; }
    public boolean isFallback() { return responseSource == AssistantResponseSource.FALLBACK; }
    public Instant getCreatedAt() { return createdAt; }
}
