package co.posgomez.server.monitoring;

import co.posgomez.api.monitoring.ErrorLog;
import co.posgomez.application.gold.RateService;
import co.posgomez.application.security.OrganizationService;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.security.Station;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Monitoring screen for the owner: is the cloud healthy, which stations stopped syncing, which rates are expired
 * and how many unexpected errors there were. An external monitor (for example UptimeRobot) should also call
 * /actuator/health every few minutes to warn when the cloud is down.
 */
@RestController
@RequestMapping("/api/monitoring")
class MonitoringController {

    private final OrganizationService organization;
    private final RateService rates;
    private final ErrorLog errors;
    private final Clock clock;
    private final Duration staleAfter;
    private final Instant startedAt;

    MonitoringController(OrganizationService organization, RateService rates, ErrorLog errors, Clock clock,
                         @Value("${pos.monitoring.station-stale-hours:24}") long staleHours) {
        this.organization = organization;
        this.rates = rates;
        this.errors = errors;
        this.clock = clock;
        this.staleAfter = Duration.ofHours(staleHours);
        this.startedAt = clock.instant();
    }

    @GetMapping
    @Transactional(readOnly = true)
    Status status(Scope who) {
        who.require(Permission.MANAGE_SYSTEM);
        Instant now = clock.instant();
        List<StationStatus> stations = organization.listStations(who).stream().filter(s -> !s.revoked())
                .map(s -> StationStatus.of(s, now, staleAfter)).toList();
        List<String> expiredRates = rates.current().stream().filter(c -> c.rate() == null || c.expired())
                .map(c -> c.karat().code()).toList();
        boolean attention = stations.stream().anyMatch(StationStatus::stale) || !expiredRates.isEmpty()
                || errors.lastDay() > 0;
        return new Status(attention, startedAt, Duration.between(startedAt, now).toMinutes(), errors.lastDay(),
                errors.last(), staleAfter.toHours(), stations, expiredRates);
    }

    /**
     * @param attention true when something needs a look: a station without sync, an expired rate or errors
     */
    record Status(boolean attention, Instant startedAt, long uptimeMinutes, int errorsLastDay,
                  ErrorLog.LastError lastError, long staleAfterHours, List<StationStatus> stations,
                  List<String> expiredRates) {
    }

    /**
     * @param hoursWithoutSync null if it never synced
     * @param stale            never synced, or longer than the allowed hours without syncing
     */
    record StationStatus(UUID id, String name, UUID branchId, String prefix, Instant lastSyncAt, Long hoursWithoutSync,
                         boolean stale) {
        static StationStatus of(Station s, Instant now, Duration staleAfter) {
            Duration without = s.lastSyncAt() == null ? null : Duration.between(s.lastSyncAt(), now);
            return new StationStatus(s.id(), s.name(), s.branchId(), s.prefix(), s.lastSyncAt(),
                    without == null ? null : without.toHours(), without == null || without.compareTo(staleAfter) > 0);
        }
    }
}
