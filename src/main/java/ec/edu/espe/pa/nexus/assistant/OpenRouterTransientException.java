package ec.edu.espe.pa.nexus.assistant;

public class OpenRouterTransientException extends OpenRouterException {
    public OpenRouterTransientException(String message) {
        super(message);
    }

    public OpenRouterTransientException(String message, Throwable cause) {
        super(message, cause);
    }
}
