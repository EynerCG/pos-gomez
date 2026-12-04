package co.posgomez.domain.common;

/**
 * Units in which gold is weighed in Colombia. Everything is stored in grams (milligrams in the database); the
 * other units are only for entering and showing weights. Their size in grams is in
 * {@link co.posgomez.domain.gold.WeightEquivalences}, except the troy ounce, which is exact.
 */
public enum WeightUnit {
    /** Gram: the base unit (scales, refineries, DIAN). */
    GRAM,
    /** Castellano: 4.6 g according to Banco de la República; used by miners. */
    CASTELLANO,
    /** Tomín: 1/8 castellano, 0.575 g according to Banco de la República. */
    TOMIN,
    /** Real: half a tomín, 0.287 g according to Banco de la República. */
    REAL,
    /** Grano: 1/12 tomín (castellano = 96 granos), 0.048 g by default. */
    GRAIN,
    /** Troy ounce: 31.1034768 g, the unit of the international price. */
    TROY_OUNCE
}
