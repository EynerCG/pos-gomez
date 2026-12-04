package co.posgomez.persistence.gold;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "settings")
public class SettingsEntity {

    @Id
    @Column(length = 10)
    String id;

    @Column(name = "rate_rounding_mode", nullable = false)
    String rateRoundingMode;

    @Column(name = "rate_rounding_cents", nullable = false)
    long rateRoundingCents;

    @Column(name = "total_rounding_mode", nullable = false)
    String totalRoundingMode;

    @Column(name = "total_rounding_cents", nullable = false)
    long totalRoundingCents;

    @Column(name = "buy_margin_hundredths", nullable = false)
    int buyMarginHundredths;

    @Column(name = "max_rate_age_minutes", nullable = false)
    int maxRateAgeMinutes;

    @Column(name = "max_adjustment_hundredths", nullable = false)
    int maxAdjustmentHundredths;

    @Column(name = "loss_tolerance_hundredths", nullable = false)
    int lossToleranceHundredths;

    @Column(name = "company_name", nullable = false)
    String companyName;

    @Column(name = "company_tax_id", nullable = false)
    String companyTaxId;

    @Column(name = "company_address", nullable = false)
    String companyAddress;

    @Column(name = "company_phone", nullable = false)
    String companyPhone;

    @Column(name = "receipt_format", length = 12, nullable = false)
    String receiptFormat;

    @Column(name = "weight_decimals", nullable = false)
    int weightDecimals;

    @Column(name = "castellano_mg", nullable = false)
    int castellanoMg;

    @Column(name = "tomin_mg", nullable = false)
    int tominMg;

    @Column(name = "real_mg", nullable = false)
    int realMg;

    @Column(name = "grain_mg", nullable = false)
    int grainMg;

    @Column(name = "yearly_numbering", nullable = false)
    boolean yearlyNumbering;

    @Column(name = "updated_at_ms", nullable = false)
    long updatedAtMs;

    protected SettingsEntity() {
    }
}
