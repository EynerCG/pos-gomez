package co.posgomez.persistence.gold;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reference_quotes")
public class QuoteEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "fine_gram_cents", nullable = false)
    long fineGramCents;

    @Column(name = "usd_per_ounce_milli")
    Long usdPerOunceMilli;

    @Column(name = "trm_milli")
    Long trmMilli;

    @Column(name = "source", length = 120, nullable = false)
    String source;

    @Column(name = "quoted_at_ms", nullable = false)
    long quotedAtMs;

    @Column(name = "responsible_id", length = 36)
    String responsibleId;

    protected QuoteEntity() {
    }
}
