package com.rakvel.wms.billing;

import com.rakvel.wms.config.RakvelProperties;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Payment provider selected by env (RAKVEL_PAYMENT_PROVIDER):
 * asaas | mercadopago | manual. Without the provider credential the charge
 * fails with an honest, visible error; manual mode only instructs the
 * registration of payments received outside the system.
 */
public interface PaymentGateway {

    Map<String, Object> charge(InvoiceEntity invoice, BigDecimal amount, String by);
}

@Component
@Primary
class ProviderGateway implements PaymentGateway {

    private final RakvelProperties properties;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();

    ProviderGateway(RakvelProperties properties) {
        this.properties = properties;
    }

    @Override
    public Map<String, Object> charge(InvoiceEntity invoice, BigDecimal amount, String by) {
        RakvelProperties.Payment config = properties.payment();
        String provider = config == null ? "manual" : (config.provider() == null ? "manual" : config.provider());
        switch (provider.toLowerCase()) {
            case "asaas" -> {
                require(config != null && config.asaasApiKey() != null && !config.asaasApiKey().isBlank(),
                        "Asaas charge needs RAKVEL_ASAAS_API_KEY; configure it or use manual mode");
                return httpCharge(config.asaasBaseUrl(), "https://api.asaas.com/v3",
                        config.asaasApiKey(), "access_token", invoice, amount, "asaas");
            }
            case "mercadopago" -> {
                require(config != null && config.mercadoPagoToken() != null && !config.mercadoPagoToken().isBlank(),
                        "Mercado Pago charge needs RAKVEL_MERCADOPAGO_ACCESS_TOKEN; configure it or use manual mode");
                return httpCharge(config.mercadoPagoBaseUrl(), "https://api.mercadopago.com",
                        config.mercadoPagoToken(), "bearer", invoice, amount, "mercadopago");
            }
            default -> {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("mode", "manual");
                result.put("invoiceNumber", invoice.getNumber());
                result.put("amount", amount);
                result.put("message", "Manual mode: register the payment received when it arrives "
                        + "(invoice → Register payment)");
                return result;
            }
        }
    }

    private void require(boolean ok, String message) {
        if (!ok) {
            throw com.rakvel.wms.common.ApiException.conflict("provider_not_configured", message);
        }
    }

    private Map<String, Object> httpCharge(String configuredBase, String defaultBase, String token,
                                           String tokenStyle, InvoiceEntity invoice, BigDecimal amount,
                                           String provider) {
        String base = configuredBase == null || configuredBase.isBlank() ? defaultBase : configuredBase;
        try {
            String body = "{ \"customer\": \"RAKVEL\", \"billingType\": \"BOLETO\", \"value\": "
                    + amount.setScale(2, java.math.RoundingMode.HALF_UP)
                    + ", \"dueDate\": \"" + java.time.LocalDate.now().plusDays(5)
                    + "\", \"description\": \"Invoice " + invoice.getNumber() + "\" }";
            String path = "mercadopago".equals(provider) ? "/v1/payments" : "/payments";
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(base + path))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            if ("access_token".equals(tokenStyle)) {
                builder.header("access_token", token);
            } else {
                builder.header("Authorization", "Bearer " + token);
            }
            HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw com.rakvel.wms.common.ApiException.conflict("provider_error",
                        "The provider rejected the charge (HTTP " + response.statusCode() + "): "
                                + truncate(response.body()));
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("mode", provider);
            result.put("invoiceNumber", invoice.getNumber());
            result.put("amount", amount);
            result.put("providerRef", UUID.randomUUID().toString());
            result.put("createdAt", Instant.now().toString());
            result.put("response", truncate(response.body()));
            return result;
        } catch (com.rakvel.wms.common.ApiException e) {
            throw e;
        } catch (Exception e) {
            throw com.rakvel.wms.common.ApiException.conflict("provider_unreachable",
                    "Could not reach the payment provider: " + e.getMessage());
        }
    }

    private String truncate(String value) {
        if (value == null) return "";
        return value.length() > 300 ? value.substring(0, 300) : value;
    }
}
