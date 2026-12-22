package com.rakvel.wms.billing;

import com.rakvel.wms.config.RakvelProperties;
import com.rakvel.wms.master.TariffLineEntity;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * SMTP e-mail (invoices and alerts). Without RAKVEL_SMTP_HOST the send fails
 * with an honest error that surfaces in the interface.
 */
@Service
public class EmailService {

    private final RakvelProperties properties;
    private final JavaMailSender mailSender;

    public EmailService(RakvelProperties properties,
                        org.springframework.beans.factory.ObjectProvider<JavaMailSender> mailSender) {
        this.properties = properties;
        this.mailSender = mailSender.getIfAvailable();
    }

    public boolean configured() {
        return properties.smtp() != null && properties.smtp().configured() && mailSender != null;
    }

    public Map<String, Object> status() {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("configured", configured());
        if (!configured()) {
            map.put("reason", properties.smtp() == null || !properties.smtp().configured()
                    ? "RAKVEL_SMTP_HOST is not set"
                    : "Mail sender unavailable (check SMTP settings)");
        }
        return map;
    }

    public String sendInvoice(InvoiceEntity invoice) {
        if (!configured()) {
            throw com.rakvel.wms.common.ApiException.conflict("smtp_not_configured",
                    "E-mail sending needs RAKVEL_SMTP_HOST/PORT/USER/PASS configured; "
                            + "the invoice can be downloaded from the interface in the meantime");
        }
        StringBuilder html = new StringBuilder(2048);
        html.append("<html><body style=\"font-family:Arial,sans-serif;color:#15181C\">");
        html.append("<h2 style=\"color:#1D4270\">Invoice ").append(invoice.getNumber()).append("</h2>");
        html.append("<p>").append(invoice.getDepositor().getName()).append(" — period ")
                .append(invoice.getPeriodStart().format(FMT)).append(" to ")
                .append(invoice.getPeriodEnd().format(FMT)).append("</p>");
        html.append("<table cellpadding=\"6\" cellspacing=\"0\" border=\"1\" style=\"border-collapse:collapse\">");
        html.append("<tr style=\"background:#F6F5F2\"><th align=\"left\">Service</th>")
                .append("<th align=\"right\">Qty</th><th align=\"right\">Unit</th>")
                .append("<th align=\"right\">Amount</th></tr>");
        for (InvoiceLineEntity line : invoice.getLines()) {
            html.append("<tr><td>").append(line.getDescription())
                    .append("</td><td align=\"right\">").append(line.getQty())
                    .append("</td><td align=\"right\">").append(line.getUnitPrice())
                    .append("</td><td align=\"right\">").append(BillingService.money(line.getAmount()))
                    .append("</td></tr>");
        }
        html.append("<tr><th colspan=\"3\" align=\"right\">Total</th><th align=\"right\">")
                .append(BillingService.money(invoice.getTotal())).append("</th></tr>");
        html.append("</table>");
        html.append("<p style=\"color:#545A62\">Calculation memory available in the Rakvel billing screen.</p>");
        html.append("</body></html>");

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(properties.smtp().from());
            if (invoice.getDepositor().getEmail() == null || invoice.getDepositor().getEmail().isBlank()) {
                throw com.rakvel.wms.common.ApiException.conflict("depositor_email_missing",
                        "This depositor has no e-mail registered; add one before sending");
            }
            helper.setTo(invoice.getDepositor().getEmail());
            helper.setSubject("Rakvel invoice " + invoice.getNumber());
            helper.setText(html.toString(), true);
            mailSender.send(message);
            return "Sent to " + invoice.getDepositor().getEmail();
        } catch (com.rakvel.wms.common.ApiException e) {
            throw e;
        } catch (Exception e) {
            throw com.rakvel.wms.common.ApiException.conflict("smtp_send_failed",
                    "The SMTP server rejected the message: " + e.getMessage());
        }
    }

    private static final DateTimeFormatter FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    public static String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
