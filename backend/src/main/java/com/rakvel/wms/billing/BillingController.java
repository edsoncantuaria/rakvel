package com.rakvel.wms.billing;

import com.rakvel.wms.auth.JwtService;
import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.auth.UserEntity;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.common.Ids;
import com.rakvel.wms.master.DepositorEntity;
import com.rakvel.wms.master.DepositorRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/billing")
public class BillingController {

    public interface Dtos {
        record PreviewIn(@NotNull Long depositorId, @NotNull LocalDate start, @NotNull LocalDate end) {}
        record IssueIn(@NotNull Long depositorId, @NotNull LocalDate start, @NotNull LocalDate end,
                       @NotNull @Min(1) @Max(12) Integer installments) {}
        record PaymentIn(@NotNull @DecimalMin("0.01") BigDecimal amount, @NotBlank String method,
                         String note) {}
        record ServiceEntryIn(@NotNull Long depositorId, @NotNull LocalDate day, @NotBlank String description,
                              @NotNull @DecimalMin("0.001") BigDecimal qty) {}
    }

    private final InvoiceService invoices;
    private final BillingService billing;
    private final EmailService email;
    private final DepositorRepository depositors;
    private final ServiceEntryRepository serviceEntries;

    public BillingController(InvoiceService invoices, BillingService billing, EmailService email,
                             DepositorRepository depositors, ServiceEntryRepository serviceEntries) {
        this.invoices = invoices;
        this.billing = billing;
        this.email = email;
        this.depositors = depositors;
        this.serviceEntries = serviceEntries;
    }

    private void requireFinance() {
        JwtService.Principal principal = RakvelAuthFilter.current();
        if (principal.apiKey() || principal.role() == UserEntity.Role.DEPOSITOR
                || principal.role() == UserEntity.Role.OPERATOR) {
            throw ApiException.forbidden("finance_required",
                    "Billing screens are for finance, supervisors and administrators");
        }
    }

    /** Preview with line-by-line calculation memory (finance only; portal sees issued invoices). */
    @PostMapping("/preview")
    public Map<String, Object> preview(@Valid @RequestBody Dtos.PreviewIn body) {
        requireFinance();
        BillingService.Calculation calc = billing.calculate(body.depositorId(), body.start(), body.end());
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("depositorName", calc.depositor().getName());
        map.put("contractNumber", calc.contract().getNumber());
        map.put("periodStart", calc.periodStart().toString());
        map.put("periodEnd", calc.periodEnd().toString());
        map.put("lines", calc.lines().stream().map(l -> Map.<String, Object>of(
                "service", l.service(), "description", l.description(), "qty", l.qty(),
                "unitPrice", l.unitPrice(), "amount", l.amount(), "calcDetail", l.calcDetail())).toList());
        map.put("subtotal", calc.subtotal());
        map.put("minimumApplied", calc.minimumApplied());
        map.put("total", calc.total());
        return map;
    }

    @PostMapping("/invoices")
    public Map<String, Object> issue(@Valid @RequestBody Dtos.IssueIn body) {
        requireFinance();
        InvoiceEntity invoice = invoices.issue(body.depositorId(), body.start(), body.end(),
                body.installments(), RakvelAuthFilter.currentActor());
        return Map.of("id", invoice.getId(), "number", invoice.getNumber(), "total", invoice.getTotal());
    }

    @GetMapping("/invoices")
    public List<Map<String, Object>> listInvoices() {
        JwtService.Principal principal = RakvelAuthFilter.current();
        List<InvoiceEntity> list;
        if (principal.role() == UserEntity.Role.DEPOSITOR) {
            list = principal.depositorId() == null ? List.of()
                    : invoices.listByDepositor(principal.depositorId());
        } else {
            list = invoices.listAll();
        }
        return list.stream().limit(200).map(i -> {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            map.put("id", i.getId());
            map.put("number", i.getNumber());
            map.put("depositorId", i.getDepositor().getId());
            map.put("depositorName", i.getDepositor().getName());
            map.put("periodStart", i.getPeriodStart().toString());
            map.put("periodEnd", i.getPeriodEnd().toString());
            map.put("status", i.getStatus().name());
            map.put("total", i.getTotal());
            map.put("paidTotal", i.getPaidTotal());
            map.put("installments", i.getInstallments());
            map.put("outstanding", i.getTotal().subtract(i.getPaidTotal()));
            map.put("issuedAt", i.getIssuedAt() == null ? null : i.getIssuedAt().toString());
            return map;
        }).toList();
    }

    @GetMapping("/invoices/{id}")
    public Map<String, Object> invoice(@PathVariable Long id) {
        InvoiceEntity invoice = invoices.invoice(id);
        JwtService.Principal principal = RakvelAuthFilter.current();
        if (principal.role() == UserEntity.Role.DEPOSITOR
                && !invoice.getDepositor().getId().equals(principal.depositorId())) {
            throw ApiException.forbidden("not_your_invoice", "This invoice belongs to another depositor");
        }
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", invoice.getId());
        map.put("number", invoice.getNumber());
        map.put("depositorName", invoice.getDepositor().getName());
        map.put("contractNumber", invoice.getContract().getNumber());
        map.put("periodStart", invoice.getPeriodStart().toString());
        map.put("periodEnd", invoice.getPeriodEnd().toString());
        map.put("status", invoice.getStatus().name());
        map.put("total", invoice.getTotal());
        map.put("paidTotal", invoice.getPaidTotal());
        map.put("outstanding", invoice.getTotal().subtract(invoice.getPaidTotal()));
        map.put("lines", invoice.getLines().stream().map(l -> Map.<String, Object>of(
                "service", l.getService(), "description", l.getDescription(), "qty", l.getQty(),
                "unitPrice", l.getUnitPrice(), "amount", l.getAmount(),
                "calcDetail", l.getCalcDetail())).toList());
        map.put("installments", invoices.installments(id).stream().map(s -> Map.<String, Object>of(
                "number", s.getNumber(), "dueDate", s.getDueDate().toString(), "amount", s.getAmount(),
                "paidTotal", s.getPaidTotal(), "status", s.getStatus().name())).toList());
        map.put("payments", invoices.payments(id).stream().map(p -> Map.<String, Object>of(
                "id", p.getId(), "amount", p.getAmount(), "paidAt", p.getPaidAt().toString(),
                "method", p.getMethod(), "provider", p.getProvider(), "note",
                p.getNote() == null ? "" : p.getNote())).toList());
        return map;
    }

    @PostMapping("/invoices/{id}/payments")
    public Map<String, Object> registerPayment(@PathVariable Long id, @Valid @RequestBody Dtos.PaymentIn body) {
        requireFinance();
        return invoices.registerPayment(id, body.amount(), body.method(),
                RakvelAuthFilter.current().apiKey() ? "api" : "manual", null, body.note(),
                RakvelAuthFilter.currentActor());
    }

    @PostMapping("/invoices/{id}/charge")
    public Map<String, Object> charge(@PathVariable Long id) {
        requireFinance();
        return invoices.charge(id, RakvelAuthFilter.currentActor());
    }

    @PostMapping("/invoices/{id}/cancel")
    public Map<String, Object> cancel(@PathVariable Long id) {
        requireFinance();
        InvoiceEntity invoice = invoices.cancel(id, RakvelAuthFilter.currentActor());
        return Map.of("id", invoice.getId(), "status", invoice.getStatus().name());
    }

    @PostMapping("/invoices/{id}/send")
    public Map<String, Object> send(@PathVariable Long id) {
        requireFinance();
        return invoices.sendByEmail(id);
    }

    @GetMapping("/email/status")
    public Map<String, Object> emailStatus() {
        return email.status();
    }

    /** Extra VAS / handling entries feed the calculation. */
    @PostMapping("/service-entries")
    public Map<String, Object> createServiceEntry(@Valid @RequestBody Dtos.ServiceEntryIn body) {
        requireFinance();
        DepositorEntity depositor = depositors.findById(body.depositorId())
                .orElseThrow(() -> ApiException.notFound("depositor_not_found", "Depositor not found"));
        ServiceEntryEntity entry = new ServiceEntryEntity();
        entry.setDepositor(depositor);
        entry.setDay(body.day());
        entry.setDescription(body.description());
        entry.setQty(body.qty());
        entry.setCreatedBy(RakvelAuthFilter.currentActor());
        serviceEntries.save(entry);
        return Map.of("id", entry.getId());
    }

    @GetMapping("/service-entries")
    public List<Map<String, Object>> listServiceEntries() {
        return serviceEntries.findAllByOrderByIdDesc().stream().limit(100).map(s -> Map.<String, Object>of(
                "id", s.getId(), "depositorName", s.getDepositor().getName(), "day", s.getDay().toString(),
                "description", s.getDescription(), "qty", s.getQty(),
                "billed", s.getInvoiceId() != null)).toList();
    }
}
