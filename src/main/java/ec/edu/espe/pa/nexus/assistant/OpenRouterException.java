package ec.edu.espe.pa.nexus.assistant;

public abstract class OpenRouterException extends RuntimeException {
    protected OpenRouterException(String message) {
        super(message);
    }

    protected OpenRouterException(String message, Throwable cause) {
        super(message, cause);
    }
}
