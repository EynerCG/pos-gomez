package co.posgomez.domain.security;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;

import java.util.Objects;
import java.util.UUID;

/** A location (sede) of the business. Each branch has its vault, its stations and its admins. */
public record Branch(UUID id, String name, String address, boolean active) {

    public Branch {
        Objects.requireNonNull(id, "id");
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("La sede necesita un nombre");
        }
        name = name.strip();
        address = address == null ? "" : address.strip();
    }

    public static Branch create(String name, String address) {
        return new Branch(Ids.next(), name, address, true);
    }
}
