package co.posgomez.local.station;

import co.posgomez.domain.common.BusinessRuleException;

import java.util.UUID;

/**
 * Identity of this station in the cloud: the id and the secret the cloud returns once when registering it.
 * {@link #toString()} never shows the secret, so it cannot leak into a log.
 */
public record StationCredentials(String stationId, String secret) {

    public StationCredentials {
        stationId = stationId == null ? "" : stationId.strip();
        secret = secret == null ? "" : secret.strip();
        if (stationId.isEmpty() || secret.isEmpty()) {
            throw new BusinessRuleException("Indica el identificador y el secreto de la caja");
        }
        try {
            UUID.fromString(stationId);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException("El identificador de la caja no es válido");
        }
        if (stationId.contains("\n") || secret.contains("\n")) {
            throw new BusinessRuleException("El secreto de la caja no puede tener saltos de línea");
        }
    }

    @Override
    public String toString() {
        return "StationCredentials[stationId=" + stationId + ", secret=***]";
    }
}
