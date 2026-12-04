package co.posgomez.domain.purchase;

import co.posgomez.domain.common.Money;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Where the price of a purchase line came from, frozen when buying so a later base never changes it.
 * Null in lines bought before it was recorded.
 *
 * @param rateId             base (buy rate) of the line's karat in force when buying
 * @param rateSource         how that base was set ("Automática", "Manual"…)
 * @param quoteId            reference quote the base was calculated from; null for a manual base
 * @param quoteFineGramPrice price of a gram of fine gold in that quote
 * @param quoteTrm           exchange rate (COP per USD) of that quote
 * @param margin             percent the base discounts from the market; null for a manual base
 * @param adjustmentReason   why the price was changed by hand; null when the base price was used
 * @param adjustedBy         who changed it; null when the base price was used
 */
public record PriceOrigin(UUID rateId, String rateSource, UUID quoteId, Money quoteFineGramPrice, BigDecimal quoteTrm,
                          BigDecimal margin, String adjustmentReason, UUID adjustedBy) {

    public PriceOrigin {
        adjustmentReason = adjustmentReason == null || adjustmentReason.isBlank() ? null : adjustmentReason.strip();
    }

    public boolean manual() {
        return adjustedBy != null;
    }
}
