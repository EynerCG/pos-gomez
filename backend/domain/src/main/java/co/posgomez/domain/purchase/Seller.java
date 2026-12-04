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
 * @param mergedInto  seller that replaced this one when the owner merged duplicates; null for an active seller.
 *                    A merged seller is kept (old receipts point to it) but is no longer found or used.
 */
public record Seller(UUID id, DocumentType documentType, String documentNumber, String name, String phone,
                     boolean dataConsent, Instant createdAt, UUID mergedInto) {

    public Seller(UUID id, DocumentType documentType, String documentNumber, String name, String phone,
                  boolean dataConsent, Instant createdAt) {
        this(id, documentType, documentNumber, name, phone, dataConsent, createdAt, null);
    }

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
        if (id.equals(mergedInto)) {
            throw new BusinessRuleException("Un vendedor no se puede unir consigo mismo");
        }
    }

    public boolean isMerged() {
        return mergedInto != null;
    }

    /** This seller, merged into {@code survivor}: same data, no longer used. */
    public Seller mergedInto(Seller survivor) {
        if (isMerged() || survivor.isMerged()) {
            throw new BusinessRuleException("Uno de los vendedores ya fue unido a otro");
        }
        return new Seller(id, documentType, documentNumber, name, phone, dataConsent, createdAt, survivor.id());
    }

    /** New name and phone; the document and the merge do not change. */
    public Seller withContact(String newName, String newPhone) {
        requireProperName(newName);
        return new Seller(id, documentType, documentNumber, newName, newPhone, dataConsent, createdAt, mergedInto);
    }

    /**
     * A person's name: letters only (accents, spaces, apostrophes and hyphens allowed), at least 2 letters.
     * Checked only when a name is written, so sellers saved before this rule still load.
     */
    static void requireProperName(String name) {
        if (name == null || !name.strip().matches("[\\p{L}][\\p{L} '.\\-]*[\\p{L}.]")) {
            throw new BusinessRuleException("El nombre del vendedor solo puede tener letras, sin números");
        }
    }

    public static String normalize(String documentNumber) {
        return documentNumber == null ? "" : documentNumber.replaceAll("[\\s.\\-]", "").toUpperCase(Locale.ROOT);
    }

    public static Seller create(DocumentType type, String number, String name, String phone, boolean dataConsent,
                                Instant now) {
        requireProperName(name);
        return new Seller(Ids.next(), type, number, name, phone, dataConsent, now);
    }
}
