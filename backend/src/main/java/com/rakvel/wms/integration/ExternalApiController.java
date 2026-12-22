package com.rakvel.wms.integration;

import com.rakvel.wms.auth.JwtService;
import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.inbound.InboundController;
import com.rakvel.wms.outbound.OutboundController;
import com.rakvel.wms.stock.StockController;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * External API for depositor integrations, authenticated with X-API-Key
 * (depositor-bound, scoped): creates ASNs and orders, reads balances.
 */
@RestController
@RequestMapping("/api/v1/integration")
public class ExternalApiController {

    private final InboundController inbound;
    private final OutboundController outbound;
    private final StockController stock;

    public ExternalApiController(InboundController inbound, OutboundController outbound,
                                 StockController stock) {
        this.inbound = inbound;
        this.outbound = outbound;
        this.stock = stock;
    }

    private void requireScope(String scope) {
        JwtService.Principal principal = RakvelAuthFilter.current();
        if (!principal.apiKey()) {
            throw ApiException.unauthorized("api_key_required",
                    "This endpoint is for integration keys (X-API-Key)");
        }
        if (principal.scopes() == null || !principal.scopes().contains(scope)) {
            throw ApiException.forbidden("scope_missing",
                    "This key does not have the " + scope + " scope");
        }
    }

    @PostMapping("/asns")
    public Map<String, Object> createAsn(@Valid @RequestBody InboundController.Dtos.AsnIn body) {
        requireScope("asn:write");
        return inbound.createAsn(body);
    }

    @PostMapping("/orders")
    public Map<String, Object> createOrder(@Valid @RequestBody OutboundController.Dtos.OrderIn body) {
        requireScope("orders:write");
        return outbound.createOrder(body);
    }

    @GetMapping("/stock")
    public Object balances() {
        requireScope("stock:read");
        return stock.balances(null, null, null, null);
    }
}
