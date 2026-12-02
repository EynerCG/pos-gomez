package co.posgomez.server.sync;

import co.posgomez.application.gold.RateService;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.security.OrganizationService;
import co.posgomez.application.sync.StationOrganization;
import co.posgomez.application.sync.StationRates;
import co.posgomez.domain.security.Station;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * Endpoints the stations use to download what they need to work offline. Purchases and repurchase agreements
 * will be uploaded here from milestone 4.
 */
@RestController
@RequestMapping("/api/sync")
class SyncController {

    private final OrganizationService organization;
    private final RateService rates;
    private final SettingsService settings;

    SyncController(OrganizationService organization, RateService rates, SettingsService settings) {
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
}
