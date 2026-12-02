package co.posgomez.domain.security;

/** Actions the permission matrix grants or denies per role. */
public enum Permission {
    /** Buy gold, repurchase agreements (interest, extension, redemption), open and close the till. */
    OPERATE,
    /** Adjust a purchase price within the allowed range. */
    ADJUST_PRICE_IN_RANGE,
    /** Adjust outside the range, void purchases or contracts. */
    AUTHORIZE_EXCEPTIONS,
    /** Build smelting lots and sell them to the refinery or trading company. */
    SMELT_AND_SELL_LOTS,
    SET_RATES,
    /** Settings, branches, users and stations. */
    MANAGE_SYSTEM,
    /** Decide UIAF alerts as compliance officer. */
    DECIDE_ALERTS,
    VIEW_REPORTS,
    VIEW_AUDIT
}
