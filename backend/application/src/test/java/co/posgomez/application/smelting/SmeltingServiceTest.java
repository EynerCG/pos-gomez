package co.posgomez.application.smelting;

import co.posgomez.application.Fakes;
import co.posgomez.application.PurchaseFakes;
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.gold.RateService;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.PurchaseService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.OutOfScopeException;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.smelting.SmeltingLot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SmeltingServiceTest {

    final Fakes.TestClock clock = new Fakes.TestClock();
    final UUID branch = Ids.next();
    final Fakes.Karats karats = new Fakes.Karats();
    final Fakes.BuyRates rates = new Fakes.BuyRates();
    final AuditLog audit = new AuditLog(new Fakes.Audit(), clock);
    final SettingsService settings = new SettingsService(new Fakes.SettingsStore(), audit, clock);
    final RateService rateService = new RateService(karats, new Fakes.Quotes(), rates, settings, audit, clock);
    final PurchaseFakes.Purchases purchases = new PurchaseFakes.Purchases();
    final PurchaseFakes.Ledger ledger = new PurchaseFakes.Ledger();
    final PurchaseFakes.Lots lots = new PurchaseFakes.Lots();
    final PurchaseFakes.Numbers numbers = new PurchaseFakes.Numbers();
    final PurchaseFakes.Changes changes = new PurchaseFakes.Changes();
    final PurchaseFakes.FixedPoint point = new PurchaseFakes.FixedPoint(branch, null, "WEB");
    final PurchaseFakes.Cash cash = new PurchaseFakes.Cash();
    final ShiftService shifts = new ShiftService(new PurchaseFakes.Shifts(), cash, point, audit, changes, clock);
    final PurchaseService purchaseService = new PurchaseService(new PurchaseFakes.Sellers(), purchases, cash, ledger,
            numbers, karats, rates, settings, shifts, point, audit, changes, clock);
    final SmeltingService service = new SmeltingService(lots, purchases, ledger, numbers, settings, point, audit, changes,
            clock);

    final Scope owner = new Scope(Ids.next(), Role.OWNER, Optional.empty());
    final Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(branch));
    Purchase ring;
    Purchase chain;

    @BeforeEach
    void buyTwoItems() {
        Karat k18 = rateService.createKarat(owner, "18K", "Oro 18 kilates", 750, 4);
        rateService.setManual(owner, k18.id(), Money.cop("263700"), null);
        shifts.open(admin, null, Money.cop("9000000"));
        ring = buy(k18, "5.20", "0.30");
        chain = buy(k18, "10", null);
    }

    Purchase buy(Karat karat, String gross, String deduction) {
        return purchaseService.register(admin, new PurchaseService.Request(UUID.randomUUID(), null,
                new PurchaseService.SellerData(null, Seller.DocumentType.CC, "123456", "Ana", null, true),
                List.of(new PurchaseService.LineData("Pieza", karat.id(), new BigDecimal(gross),
                        deduction == null ? null : new BigDecimal(deduction), null))));
    }

    UUID lineOf(Purchase p) {
        return p.lines().getFirst().id();
    }

    @Test
    void smeltAssayAndSellALot() {
        assertThat(service.available(admin, null)).hasSize(2);
        SmeltingService.LotView created = service.create(admin, null, List.of(lineOf(ring), lineOf(chain)), "Lote 1");
        SmeltingLot lot = created.lot();
        assertThat(lot.number()).isEqualTo("WEB-L000001");
        assertThat(lot.inputNetGrams()).isEqualTo(Grams.of("14.900"));
        // Both items left the vault and the ledger is back to zero for 18K.
        assertThat(service.available(admin, null)).isEmpty();
        assertThat(ledger.balances(branch).getFirst().grams()).isEqualByComparingTo("0");
        // A purchase already in a crucible cannot be voided.
        assertThatThrownBy(() -> purchaseService.voidPurchase(owner, ring.id(), "Error"))
                .isInstanceOf(BusinessRuleException.class);

        SmeltingService.LotView smelted = service.recordSmelting(admin, lot.id(), Grams.of("14.600"));
        // 0.300 g lost of 14.900 = 2.01 %: above the 1.5 % default tolerance.
        assertThat(smelted.lot().lossPercent()).isEqualByComparingTo("2.01");
        assertThat(smelted.lossAboveTolerance()).isTrue();

        service.recordAssay(admin, lot.id(), 745, "Laboratorio");
        SmeltingService.LotView sold = service.sell(admin, lot.id(), "Fundidora del Valle", "900111222", null,
                Money.cop("395000"), Money.cop("50000"));
        // 14.600 × 0.745 = 10.877 g fine × 395,000 = 4,296,415 − 50,000 = 4,246,415; cost 3,929,130.
        assertThat(sold.lot().sale().amountReceived()).isEqualTo(Money.cop("4246415"));
        assertThat(sold.lot().profit()).isEqualByComparingTo("317285");
        assertThat(service.latest(admin, null, 10)).hasSize(1);
        assertThat(service.get(owner, lot.id()).lot().status()).isEqualTo(SmeltingLot.Status.SOLD);
        assertThat(changes.recorded).contains("SMELTING_LOT");
    }

    @Test
    void itemsMustBeInTheVaultOfTheBranch() {
        assertThatThrownBy(() -> service.create(admin, null, List.of(), null)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.create(admin, null, List.of(Ids.next()), null))
                .isInstanceOf(BusinessRuleException.class);
        SmeltingLot lot = service.create(admin, null, List.of(lineOf(ring)), null).lot();
        assertThatThrownBy(() -> service.create(admin, null, List.of(lineOf(ring)), null))
                .isInstanceOf(BusinessRuleException.class);
        Scope other = new Scope(Ids.next(), Role.ADMIN, Optional.of(Ids.next()));
        assertThatThrownBy(() -> service.get(other, lot.id())).isInstanceOf(OutOfScopeException.class);
    }
}
