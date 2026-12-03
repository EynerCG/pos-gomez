package co.posgomez.server.gold;

import co.posgomez.application.gold.MarketPrices;
import co.posgomez.domain.security.Scope;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Our own market price API: the owner asks for the international gold price and the TRM now, or sees the last
 * attempt. If a check fails the answer says why and nothing is registered (the manual quote keeps working).
 */
@RestController
@RequestMapping("/api/gold/market")
class MarketController {

    private final MarketPrices market;

    MarketController(MarketPrices market) {
        this.market = market;
    }

    @PostMapping("/refresh")
    MarketPrices.Result refresh(Scope who) {
        return market.refresh(who);
    }

    /** 204 when nothing was asked since the cloud started. */
    @GetMapping
    ResponseEntity<MarketPrices.Result> last(Scope who) {
        MarketPrices.Result last = market.last(who);
        return last == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(last);
    }
}
