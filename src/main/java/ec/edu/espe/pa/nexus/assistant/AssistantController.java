package ec.edu.espe.pa.nexus.assistant;

import ec.edu.espe.pa.nexus.dto.WorkspaceDtos.PageResponse;
import ec.edu.espe.pa.nexus.service.PaginationValidator;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import reactor.core.publisher.Mono;

@Controller
@ResponseBody
@RequestMapping("/api/assistant/messages")
public class AssistantController {
    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<AssistantMessageResponse> ask(@Valid @RequestBody AssistantMessageRequest request) {
        return assistantService.ask(request.question().trim(), request.context());
    }

    @GetMapping
    public PageResponse<AssistantMessageResponse> history(
            @RequestParam(defaultValue = "" + PaginationValidator.DEFAULT_PAGE) int page,
            @RequestParam(defaultValue = "" + PaginationValidator.DEFAULT_SIZE) int size) {
        return assistantService.history(page, size);
    }
}
