package co.posgomez.application;

import co.posgomez.domain.security.Scope;

import java.util.UUID;

/**
 * Where an operation happens: which branch, which station and which receipt prefix.
 * On the station it is the registered station; in the cloud it is the user's branch (or the one the owner picks).
 */
public interface OperatingPoint {

    /**
     * @param requestedBranch branch chosen by the owner in the cloud; ignored on the station and for admins
     */
    Location locate(Scope who, UUID requestedBranch);

    /**
     * @param stationId null when operating from the cloud (web)
     * @param prefix    start of the receipt numbers
     */
    record Location(UUID branchId, UUID stationId, String prefix) {
    }
}
