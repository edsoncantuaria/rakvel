package com.rakvel.wms.auth;

import com.rakvel.wms.TestBase;
import com.rakvel.wms.billing.InvoiceEntity;
import com.rakvel.wms.billing.InvoiceRepository;
import com.rakvel.wms.billing.InstallmentEntity;
import com.rakvel.wms.billing.InstallmentRepository;
import com.rakvel.wms.master.*;
import com.rakvel.wms.stock.StockEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * RBAC and multi-depositor isolation: a depositor account sees only its own
 * stock, orders and invoices; billing previews are finance-only.
 */
class RbacIsolationTest extends TestBase {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder encoder;
    @Autowired
    private InvoiceRepository invoices;
    @Autowired
    private InstallmentRepository installments;

    private String adminToken;

    private String setupAdmin() throws Exception {
        String response = mvc.perform(post("/api/v1/auth/setup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@test.local\",\"password\":\"admin-pass-1\",\"name\":\"Admin\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        com.fasterxml.jackson.databind.JsonNode node =
                new com.fasterxml.jackson.databind.ObjectMapper().readTree(response);
        return node.get("token").asText();
    }

    @Test
    void depositorUserSeesOnlyOwnDataAndBillingIsFinanceOnly() throws Exception {
        adminToken = setupAdmin();

        // Second setup attempt is refused.
        mvc.perform(post("/api/v1/auth/setup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"other@test.local\",\"password\":\"other-pass-1\",\"name\":\"Other\"}"))
                .andExpect(status().isConflict());

        WarehouseEntity wh = warehouse("WRB");
        DepositorEntity depA = depositor("Depositor A", "41414141000141");
        DepositorEntity depB = depositor("Depositor B", "42424242000142");
        SkuEntity skuA = sku(depA, "A-SKU", "PACK", false, false, null, null, "0.01");
        SkuEntity skuB = sku(depB, "B-SKU", "PACK", false, false, null, null, "0.01");
        putStock(wh, depA, skuA, wh.getCode() + "-R01-P01-N1-A", null, null,
                new BigDecimal("10"), StockEntity.StockStatus.AVAILABLE);
        putStock(wh, depB, skuB, wh.getCode() + "-R01-P02-N1-A", null, null,
                new BigDecimal("20"), StockEntity.StockStatus.AVAILABLE);

        // Depositor-bound account created by the admin.
        mvc.perform(post("/api/v1/auth/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"dep-a@test.local\",\"password\":\"dep-pass-12\",\"name\":\"Dep A\"," +
                                "\"role\":\"DEPOSITOR\",\"depositorId\":" + depA.getId() + "}"))
                .andExpect(status().isOk());

        // Real login for the depositor account.
        String loginResponse = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"dep-a@test.local\",\"password\":\"dep-pass-12\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("DEPOSITOR"))
                .andReturn().getResponse().getContentAsString();
        com.fasterxml.jackson.databind.JsonNode node =
                new com.fasterxml.jackson.databind.ObjectMapper().readTree(loginResponse);
        String depAToken = node.get("token").asText();

        // Stock list shows only depositor A's balances.
        String stockResponse = mvc.perform(get("/api/v1/stock")
                        .header("Authorization", "Bearer " + depAToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(stockResponse).contains("A-SKU").doesNotContain("B-SKU");

        // Invoices: only own invoice is listed; B's invoice is forbidden.
        invoices.save(invoiceFor(depA));
        InvoiceEntity invoiceB = invoices.save(invoiceFor(depB));
        String invoiceList = mvc.perform(get("/api/v1/billing/invoices")
                        .header("Authorization", "Bearer " + depAToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(invoiceList).contains("Depositor A").doesNotContain("Depositor B");

        mvc.perform(get("/api/v1/billing/invoices/" + invoiceB.getId())
                        .header("Authorization", "Bearer " + depAToken))
                .andExpect(status().isForbidden());

        // Billing preview is finance-only (depositor account cannot call it).
        mvc.perform(post("/api/v1/billing/preview")
                        .header("Authorization", "Bearer " + depAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"depositorId\":" + depA.getId() + ",\"start\":\"2026-01-01\",\"end\":\"2026-01-31\"}"))
                .andExpect(status().isForbidden());

        // Operators cannot block lots (supervisor/admin only).
        UserEntity operator = new UserEntity();
        operator.setEmail("op@test.local");
        operator.setName("Operator");
        operator.setPasswordHash(encoder.encode("op-pass-123"));
        operator.setRole(UserEntity.Role.OPERATOR);
        users.save(operator);
        String operatorToken = jwtService.issue(operator);
        mvc.perform(post("/api/v1/stock/lots/block")
                        .header("Authorization", "Bearer " + operatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":" + skuA.getId() + ",\"lotCode\":\"L1\",\"reason\":\"recall\"}"))
                .andExpect(status().isForbidden());

        // Without a token, protected endpoints are rejected (401/403).
        mvc.perform(get("/api/v1/stock")).andExpect(status().is4xxClientError());
        // Invalid token is rejected.
        mvc.perform(get("/api/v1/stock").header("Authorization", "Bearer not-a-token"))
                .andExpect(status().is4xxClientError());
    }

    private InvoiceEntity invoiceFor(DepositorEntity depositor) {
        ContractEntity contract = contract(depositor, BigDecimal.TEN, java.util.Map.of());
        InvoiceEntity invoice = new InvoiceEntity();
        invoice.setNumber("INV-" + depositor.getId() + "-" + System.nanoTime());
        invoice.setDepositor(depositor);
        invoice.setContract(contract);
        invoice.setPeriodStart(LocalDate.now().minusMonths(1));
        invoice.setPeriodEnd(LocalDate.now());
        invoice.setStatus(InvoiceEntity.Status.ISSUED);
        invoice.setTotal(new BigDecimal("90.00"));
        invoice.setPaidTotal(BigDecimal.ZERO);
        invoice.setInstallments(1);
        invoice.setIssuedAt(java.time.Instant.now());
        invoices.save(invoice);
        InstallmentEntity installment = new InstallmentEntity();
        installment.setInvoice(invoice);
        installment.setNumber(1);
        installment.setDueDate(LocalDate.now().plusMonths(1));
        installment.setAmount(new BigDecimal("90.00"));
        installments.save(installment);
        return invoice;
    }
}
