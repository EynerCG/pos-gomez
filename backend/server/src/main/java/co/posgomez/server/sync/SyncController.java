package co.posgomez.server.sync;

import co.posgomez.application.gold.RateService;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.security.OrganizationService;
import co.posgomez.application.sync.ChangeFeed;
import co.posgomez.application.sync.StationOrganization;
import co.posgomez.application.sync.StationRates;
import co.posgomez.application.sync.StationUpload;
import co.posgomez.domain.security.Station;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * Endpoints the stations use to download what they need to work offline and to upload what they did
 * (outbox, ADR-003).
 */
@RestController
@RequestMapping("/api/sync")
class SyncController {

    private final OrganizationService organization;
    private final RateService rates;
    private final SettingsService settings;
    private final StationUpload.Apply applyUpload;
    private final ChangeFeed.Reader changes;

    SyncController(OrganizationService organization, RateService rates, SettingsService settings,
                   StationUpload.Apply applyUpload, ChangeFeed.Reader changes) {
        this.changes = changes;
        this.applyUpload = applyUpload;
        this.organization = organization;
        this.rates = rates;
        this.settings = settings;
    }

    /**
     * Branch of the station and the users who can sign in on it (those of its branch and the owners), with
     * their Argon2 password hash: this way the station validates sign-ins offline (ADR-008).
     */
    @GetMapping("/organization")
    @Transactional(readOnly = true)
    StationOrganization organization(@RequestAttribute(StationSecurityConfig.STATION_ATTRIBUTE) Station station) {
        return StationOrganization.of(station, organization.branchOfStation(station),
                organization.usersForStation(station));
    }

    /** Karats, the current rate of each one and the settings: what the station needs to buy offline. */
    @GetMapping("/rates")
    @Transactional(readOnly = true)
    StationRates rates() {
        return new StationRates(rates.karats(),
                rates.current().stream().map(RateService.CurrentRate::rate).filter(Objects::nonNull).toList(),
                settings.get());
    }

    /**
     * Shifts, sellers, purchases, cash and ledger movements and lots done on the station. Idempotent: the station
     * may retry the same upload. Returns what was accepted and what was rejected (with the reason).
     */
    @PostMapping("/upload")
    @Transactional
    StationUpload.Result upload(@RequestAttribute(StationSecurityConfig.STATION_ATTRIBUTE) Station station,
                      @RequestBody StationUpload upload) {
        return applyUpload.apply(station, upload);
    }

    /**
     * What changed in the branch of the station after its cursor, done by the cloud or by other stations.
     * The station applies it and asks again with the new cursor until nothing is left.
     */
    @GetMapping("/changes")
    @Transactional(readOnly = true)
    ChangeFeed.Download changes(@RequestAttribute(StationSecurityConfig.STATION_ATTRIBUTE) Station station,
                                @RequestParam(defaultValue = "0") long after,
                                @RequestParam(defaultValue = "500") int limit) {
        return changes.changesFor(station, after, limit);
    }
}
