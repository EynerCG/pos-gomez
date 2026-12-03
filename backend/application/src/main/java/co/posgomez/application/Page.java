package co.posgomez.application;

import co.posgomez.domain.common.BusinessRuleException;

/**
 * A page of a list, newest first: page 0 has the first {@code size} items, page 1 the next ones, and so on.
 * A page with fewer than {@code size} items is the last one.
 *
 * @param number page number, from 0
 * @param size   items per page, already limited by the use case
 */
public record Page(int number, int size) {

    public Page {
        if (number < 0) {
            throw new BusinessRuleException("La página debe ser 0 o mayor");
        }
        if (size < 1) {
            throw new BusinessRuleException("El tamaño de la página debe ser 1 o mayor");
        }
    }

    /** First page, for callers that only want the latest items. */
    public static Page first(int size) {
        return new Page(0, size);
    }

    /** @param max largest size a use case allows */
    public static Page of(int number, int size, int max) {
        return new Page(number, Math.clamp(size, 1, max));
    }

    /** Items to skip. */
    public long offset() {
        return (long) number * size;
    }
}
