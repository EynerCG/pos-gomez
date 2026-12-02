package co.posgomez.persistence.gold;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "buy_rates")
public class BuyRateEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "karat_id", length = 36, nullable = false)
    String karatId;

    @Column(name = "exact_cents", nullable = false)
    long exactCents;

    @Column(name = "price_cents", nullable = false)
    long priceCents;

    @Column(name = "effective_from_ms", nullable = false)
    long effectiveFromMs;

    @Column(name = "source", length = 120, nullable = false)
    String source;

    @Column(name = "responsible_id", length = 36)
    String responsibleId;

    @Column(name = "quote_id", length = 36)
    String quoteId;

    @Column(name = "margin_hundredths")
    Integer marginHundredths;

    protected BuyRateEntity() {
    }
}
