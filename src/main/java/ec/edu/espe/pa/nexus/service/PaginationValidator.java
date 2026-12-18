package ec.edu.espe.pa.nexus.service;

import ec.edu.espe.pa.nexus.exception.BadRequestException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PaginationValidator {
    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 100;

    private PaginationValidator() {}

    public static Pageable of(int page, int size, Sort sort) {
        if (page < 0) {
            throw new BadRequestException("El parámetro page debe ser mayor o igual a 0");
        }
        if (size <= 0) {
            throw new BadRequestException("El parámetro size debe ser mayor que 0");
        }
        if (size > MAX_SIZE) {
            throw new BadRequestException("El tamaño máximo de página es " + MAX_SIZE);
        }
        return PageRequest.of(page, size, sort);
    }
}
