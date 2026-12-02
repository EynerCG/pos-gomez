package co.posgomez.domain.purchase;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Person or company who sells gold to the business (basic data, milestone 4). Full DIAN data, KYC and RUCOM
 * arrive with milestone 3. Unique by document type and number.
 *
 * @param dataConsent authorization to process personal data (Ley 1581); required to buy from them
 */
public record Seller(UUID id, DocumentType documentType, String documentNumber, String name, String phone,
                     boolean dataConsent, Instant createdAt) {

    public enum DocumentType {
        /** Cédula de ciudadanía. */
        CC,
        /** Cédula de extranjería. */
        CE,
        NIT,
        PASSPORT,
        /** Permiso por protección temporal. */
        PPT
    }

    public Seller {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(documentType, "documentType");
        Objects.requireNonNull(createdAt, "createdAt");
        documentNumber = normalize(documentNumber);
        if (!documentNumber.matches("[A-Z0-9]{3,20}")) {
            throw new BusinessRuleException("El número de documento debe tener de 3 a 20 letras o números, sin puntos ni guiones");
        }
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("El vendedor necesita un nombre");
        }
        name = name.strip();
        phone = phone == null ? "" : phone.strip();
    }

    public static String normalize(String documentNumber) {
        return documentNumber == null ? "" : documentNumber.replaceAll("[\\s.\\-]", "").toUpperCase(Locale.ROOT);
    }

    public static Seller create(DocumentType type, String number, String name, String phone, boolean dataConsent,
                                Instant now) {
        return new Seller(Ids.next(), type, number, name, phone, dataConsent, now);
    }
}
