package com.rakvel.wms.billing;

import com.rakvel.wms.audit.AuditService;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.common.Ids;
import com.rakvel.wms.integration.WebhookService;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Invoice lifecycle: preview → issue (with installments) → partial payments →
 * provider charge → cancel preserving what was already paid.
 */
@Service
public class InvoiceService {

    private final InvoiceRepository invoices;
    private final InstallmentRepository installments;
    private final PaymentRepository payments;
    private final ServiceEntryRepository serviceEntries;
    private final BillingService billingService;
    private final PaymentGateway gateway;
    private final WebhookService webhooks;
    private final EmailService email;
    private final AuditService audit;

    public InvoiceService(InvoiceRepository invoices, InstallmentRepository installments,
                          PaymentRepository payments, ServiceEntryRepository serviceEntries,
                          BillingService billingService, PaymentGateway gateway,
                          WebhookService webhooks, EmailService email, AuditService audit) {
        this.invoices = invoices;
        this.installments = installments;
        this.payments = payments;
        this.serviceEntries = serviceEntries;
        this.billingService = billingService;
        this.gateway = gateway;
        this.webhooks = webhooks;
        this.email = email;
        this.audit = audit;
    }

    public BillingService.Calculation preview(Long depositorId, LocalDate start, LocalDate end) {
        return billingService.calculate(depositorId, start, end);
    }

    @Transactional
    public InvoiceEntity issue(Long depositorId, LocalDate start, LocalDate end, int installmentsCount,
                               String issuedBy) {
        if (installmentsCount < 1 || installmentsCount > 12) {
            throw ApiException.badRequest("installments_range", "Installments go from 1 to 12");
        }
        BillingService.Calculation calc = billingService.calculate(depositorId, start, end);
        if (calc.total().signum() <= 0) {
            throw ApiException.conflict("nothing_to_bill",
                    "The calculation for this period resulted in zero");
        }
        InvoiceEntity invoice = new InvoiceEntity();
        invoice.setNumber(Ids.padded("INV-", invoices.count() + 1, 6));
        invoice.setDepositor(calc.depositor());
        invoice.setContract(calc.contract());
        invoice.setPeriodStart(start);
        invoice.setPeriodEnd(end);
        invoice.setStatus(InvoiceEntity.Status.ISSUED);
        invoice.setTotal(calc.total());
        invoice.setInstallments(installmentsCount);
        invoice.setIssuedAt(Instant.now());
        invoice.setIssuedBy(issuedBy);
        for (BillingService.CalculationLine line : calc.lines()) {
            InvoiceLineEntity entity = new InvoiceLineEntity();
            entity.setInvoice(invoice);
            entity.setService(line.service());
            entity.setDescription(line.description());
            entity.setQty(line.qty());
            entity.setUnitPrice(line.unitPrice());
            entity.setAmount(line.amount());
            entity.setCalcDetail(line.calcDetail());
            invoice.getLines().add(entity);
        }
        invoices.save(invoice);
        // Mark VAS entries as billed.
        List<ServiceEntryEntity> vas = serviceEntries
                .findByDepositorIdAndDayBetweenAndInvoiceIdIsNull(depositorId, start, end);
        for (ServiceEntryEntity entry : vas) {
            entry.setInvoiceId(invoice.getId());
            serviceEntries.save(entry);
        }
        createInstallments(invoice, installmentsCount);
        audit.record("issue", "invoice", invoice.getNumber(),
                Map.of("total", invoice.getTotal(), "installments", installmentsCount));
        Map<String, Object> payload = new LinkedHashMap<String, Object>();
        payload.put("invoiceNumber", invoice.getNumber());
        payload.put("depositorId", depositorId);
        payload.put("depositorName", calc.depositor().getName());
        payload.put("total", invoice.getTotal());
        payload.put("installments", installmentsCount);
        webhooks.fire("invoice.issued", depositorId, payload);
        return invoice;
    }

    /** Splits the total into n installments; the last one absorbs rounding. */
    private void createInstallments(InvoiceEntity invoice, int count) {
        LocalDate base = LocalDate.now();
        BigDecimal perInstallment = invoice.getTotal()
                .divide(BigDecimal.valueOf(count), 2, RoundingMode.DOWN);
        BigDecimal assigned = BigDecimal.ZERO;
        for (int i = 1; i <= count; i++) {
            InstallmentEntity installment = new InstallmentEntity();
            installment.setInvoice(invoice);
            installment.setNumber(i);
            installment.setDueDate(base.plusMonths(i));
            BigDecimal amount = i == count ? invoice.getTotal().subtract(assigned) : perInstallment;
            installment.setAmount(amount);
            installments.save(installment);
            assigned = assigned.add(amount);
        }
    }

    /** Registers a (partial or full) payment received for the invoice. */
    @Transactional
    public Map<String, Object> registerPayment(Long invoiceId, BigDecimal amount, String method,
                                               String provider, String providerRef, String note,
                                               String registeredBy) {
        InvoiceEntity invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> ApiException.notFound("invoice_not_found", "Invoice not found"));
        if (invoice.getStatus() == InvoiceEntity.Status.CANCELED) {
            throw ApiException.conflict("invoice_canceled", "Canceled invoices do not receive payments");
        }
        if (invoice.getStatus() == InvoiceEntity.Status.DRAFT) {
            throw ApiException.conflict("invoice_draft", "Issue the invoice before registering payments");
        }
        BigDecimal outstanding = invoice.getTotal().subtract(invoice.getPaidTotal());
        if (amount.signum() <= 0) {
            throw ApiException.badRequest("amount_positive", "The payment must be greater than zero");
        }
        if (amount.compareTo(outstanding) > 0) {
            throw ApiException.conflict("overpayment",
                    "The outstanding balance is " + BillingService.money(outstanding));
        }
        PaymentEntity payment = new PaymentEntity();
        payment.setInvoice(invoice);
        payment.setAmount(amount);
        payment.setPaidAt(Instant.now());
        payment.setMethod(method);
        payment.setProvider(provider);
        payment.setProviderRef(providerRef);
        payment.setNote(note);
        payment.setRegisteredBy(registeredBy);
        payments.save(payment);
        invoice.setPaidTotal(invoice.getPaidTotal().add(amount).setScale(2, RoundingMode.HALF_UP));
        invoices.save(invoice);
        applyToInstallments(invoice.getId(), amount);
        return Map.of("paymentId", payment.getId(), "paidTotal", invoice.getPaidTotal(),
                "outstanding", invoice.getTotal().subtract(invoice.getPaidTotal()));
    }

    /** Charges through the configured provider; manual mode only records receipt. */
    @Transactional
    public Map<String, Object> charge(Long invoiceId, String registeredBy) {
        InvoiceEntity invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> ApiException.notFound("invoice_not_found", "Invoice not found"));
        if (invoice.getStatus() != InvoiceEntity.Status.ISSUED) {
            throw ApiException.conflict("invoice_not_issued", "Only issued invoices can be charged");
        }
        BigDecimal outstanding = invoice.getTotal().subtract(invoice.getPaidTotal());
        if (outstanding.signum() <= 0) {
            throw ApiException.conflict("nothing_outstanding", "This invoice is already fully paid");
        }
        return gateway.charge(invoice, outstanding, registeredBy);
    }

    private void applyToInstallments(Long invoiceId, BigDecimal amount) {
        List<InstallmentEntity> list = installments.findByInvoiceIdOrderByNumberAsc(invoiceId);
        BigDecimal remaining = amount;
        for (InstallmentEntity installment : list) {
            if (remaining.signum() <= 0) break;
            BigDecimal open = installment.getAmount().subtract(installment.getPaidTotal());
            if (open.signum() <= 0) continue;
            BigDecimal applied = open.min(remaining);
            installment.setPaidTotal(installment.getPaidTotal().add(applied));
            installment.setStatus(installment.getPaidTotal().compareTo(installment.getAmount()) >= 0
                    ? InstallmentEntity.Status.PAID : InstallmentEntity.Status.PARTIAL);
            installments.save(installment);
            remaining = remaining.subtract(applied);
        }
    }

    @Transactional
    public InvoiceEntity cancel(Long invoiceId, String by) {
        InvoiceEntity invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> ApiException.notFound("invoice_not_found", "Invoice not found"));
        if (invoice.getStatus() == InvoiceEntity.Status.CANCELED) {
            throw ApiException.conflict("already_canceled", "This invoice is already canceled");
        }
        // Cancel voids the outstanding balance; payments already registered are preserved.
        invoice.setStatus(InvoiceEntity.Status.CANCELED);
        invoice.setCanceledAt(Instant.now());
        invoices.save(invoice);
        audit.record("cancel", "invoice", invoice.getNumber(),
                Map.of("paid", invoice.getPaidTotal(), "total", invoice.getTotal()));
        return invoice;
    }

    public Map<String, Object> sendByEmail(Long invoiceId) {
        InvoiceEntity invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> ApiException.notFound("invoice_not_found", "Invoice not found"));
        if (invoice.getStatus() == InvoiceEntity.Status.DRAFT) {
            throw ApiException.conflict("invoice_draft", "Issue the invoice before sending");
        }
        String result = email.sendInvoice(invoice);
        return Map.of("sent", true, "detail", result);
    }

    public List<PaymentEntity> payments(Long invoiceId) {
        return payments.findByInvoiceIdOrderByIdDesc(invoiceId);
    }

    public List<InstallmentEntity> installments(Long invoiceId) {
        return installments.findByInvoiceIdOrderByNumberAsc(invoiceId);
    }

    public InvoiceEntity invoice(Long id) {
        return invoices.findById(id)
                .orElseThrow(() -> ApiException.notFound("invoice_not_found", "Invoice not found"));
    }

    public List<InvoiceEntity> listAll() {
        return invoices.findAllByOrderByIdDesc();
    }

    public List<InvoiceEntity> listByDepositor(Long depositorId) {
        return invoices.findByDepositorIdOrderByIdDesc(depositorId);
    }
}
