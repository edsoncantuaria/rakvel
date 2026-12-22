package com.rakvel.wms.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "rakvel")
public record RakvelProperties(
        String dbUrl,
        String jwtSecret,
        long jwtExpirationHours,
        Smtp smtp,
        Payment payment,
        boolean seedDemo,
        String frontendUrl) {

    public record Smtp(String host, int port, String user, String pass, String from, boolean startTls) {
        public boolean configured() {
            return host != null && !host.isBlank();
        }
    }

    public record Payment(String provider, String asaasApiKey, String asaasBaseUrl,
                          String mercadoPagoToken, String mercadoPagoBaseUrl) {
        public boolean isManual() {
            return provider == null || provider.isBlank() || "manual".equalsIgnoreCase(provider);
        }
        public boolean providerConfigured() {
            return switch (provider == null ? "" : provider.toLowerCase()) {
                case "asaas" -> asaasApiKey != null && !asaasApiKey.isBlank();
                case "mercadopago" -> mercadoPagoToken != null && !mercadoPagoToken.isBlank();
                default -> true;
            };
        }
    }
}
