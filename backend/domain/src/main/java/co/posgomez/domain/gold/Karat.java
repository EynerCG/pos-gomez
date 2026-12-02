package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Purity;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Gold grade the business buys (24K, 18K…). Each karat has a single purity: the stored value is the one
 * shown and the one used in every calculation.
 *
 * @param code      short and unique, upper case (for example "18K")
 * @param sortOrder position in lists (from highest to lowest purity)
 */
public record Karat(UUID id, String code, String name, Purity purity, boolean active, int sortOrder) {

    public Karat {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(purity, "purity");
        code = code == null ? "" : code.strip().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z0-9]{1,10}")) {
            throw new BusinessRuleException("El código de la ley debe tener de 1 a 10 letras o números");
        }
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("La ley necesita un nombre");
        }
        name = name.strip();
    }

    public static Karat create(String code, String name, Purity purity, int sortOrder) {
        return new Karat(Ids.next(), code, name, purity, true, sortOrder);
    }

    public Karat with(String newName, Purity newPurity, boolean newActive, int newSortOrder) {
        return new Karat(id, code, newName, newPurity, newActive, newSortOrder);
    }
}
