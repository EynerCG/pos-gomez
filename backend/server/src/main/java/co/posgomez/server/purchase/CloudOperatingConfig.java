package co.posgomez.server.purchase;

import co.posgomez.application.ChangeLog;
import co.posgomez.application.NotFoundException;
import co.posgomez.application.OperatingPoint;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.application.sync.StationUpload;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.security.Branch;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/**
 * How the cloud operates: from the web there is no station. An admin always works in their branch; the owner
 * picks the branch. Receipts bought from the web use the WEB prefix. The cloud has no outbox.
 */
@Configuration
class CloudOperatingConfig {

    static final String WEB_PREFIX = "WEB";

    @Bean
    OperatingPoint operatingPoint(SecurityPorts.BranchRepository branches) {
        return (who, requestedBranch) -> {
            UUID branchId = who.allBranches() ? requestedBranch : who.branchId().orElseThrow();
            if (branchId == null) {
                throw new BusinessRuleException("Indica la sede en la que vas a operar");
            }
            who.requireBranch(branchId);
            branches.byId(branchId).filter(Branch::active)
                    .orElseThrow(() -> new NotFoundException("La sede no existe o está inactiva"));
            return new OperatingPoint.Location(branchId, null, WEB_PREFIX);
        };
    }

    @Bean
    ChangeLog changeLog() {
        return (entity, id) -> { };
    }

    @Bean
    StationUpload.Apply applyStationUpload(PurchasePorts.ShiftRepository shifts, PurchasePorts.SellerRepository sellers,
                                           PurchasePorts.PurchaseRepository purchases,
                                           PurchasePorts.CashMovementRepository cash, PurchasePorts.LedgerRepository ledger,
                                           SmeltingService.SmeltingRepository lots) {
        return new StationUpload.Apply(shifts, sellers, purchases, cash, ledger, lots);
    }
}
