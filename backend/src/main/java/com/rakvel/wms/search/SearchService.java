package com.rakvel.wms.search;

import com.rakvel.wms.billing.InvoiceEntity;
import com.rakvel.wms.billing.InvoiceRepository;
import com.rakvel.wms.inbound.AsnEntity;
import com.rakvel.wms.inbound.AsnRepository;
import com.rakvel.wms.master.DepositorEntity;
import com.rakvel.wms.master.DepositorRepository;
import com.rakvel.wms.master.LocationRepository;
import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import com.rakvel.wms.outbound.OrderEntity;
import com.rakvel.wms.outbound.OrderRepository;
import com.rakvel.wms.stock.StockEntity;
import com.rakvel.wms.stock.StockRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Global search (Ctrl/Cmd+K): SKU, EAN, address, lot, order, ASN,
 * depositor and invoice.
 */
@Service
public class SearchService {

    private final SkuRepository skus;
    private final StockRepository stocks;
    private final LocationRepository locations;
    private final OrderRepository orders;
    private final AsnRepository asns;
    private final DepositorRepository depositors;
    private final InvoiceRepository invoices;

    public SearchService(SkuRepository skus, StockRepository stocks, LocationRepository locations,
                         OrderRepository orders, AsnRepository asns, DepositorRepository depositors,
                         InvoiceRepository invoices) {
        this.skus = skus;
        this.stocks = stocks;
        this.locations = locations;
        this.orders = orders;
        this.asns = asns;
        this.depositors = depositors;
        this.invoices = invoices;
    }

    public List<Map<String, Object>> search(String query) {
        List<Map<String, Object>> results = new ArrayList<>();
        if (query == null || query.isBlank()) return results;
        String q = query.trim();

        for (SkuEntity s : skus.search(q)) {
            add(results, "SKU", s.getCode(), s.getDescription() + " · " + s.getDepositor().getName(),
                    "/storage/stock?skuId=" + s.getId());
            if (results.size() >= 25) return results;
        }
        for (StockEntity s : stocks.findAll().stream()
                .filter(st -> st.getQty().signum() > 0)
                .filter(st -> q.equalsIgnoreCase(st.getLocationCode())
                        || (st.getLotCode() != null && st.getLotCode().equalsIgnoreCase(q)))
                .limit(5).toList()) {
            add(results, "STOCK", s.getLocationCode(),
                    "lot " + (s.getLotCode() == null ? "—" : s.getLotCode()) + " · qty "
                            + s.getQty().stripTrailingZeros().toPlainString(),
                    "/storage/stock?location=" + s.getLocationCode());
            if (results.size() >= 25) return results;
        }
        for (OrderEntity o : orders.findAllByOrderByIdDesc().stream()
                .filter(o -> o.getNumber().toLowerCase().contains(q.toLowerCase())
                        || o.getCarrierName().toLowerCase().contains(q.toLowerCase()))
                .limit(5).toList()) {
            add(results, "ORDER", o.getNumber(),
                    o.getDepositor().getName() + " · " + o.getStatus().name(),
                    "/outbound/orders?number=" + o.getNumber());
            if (results.size() >= 25) return results;
        }
        for (AsnEntity a : asns.findAllByOrderByIdDesc().stream()
                .filter(a -> a.getNumber().toLowerCase().contains(q.toLowerCase())
                        || (a.getReference() != null && a.getReference().toLowerCase().contains(q.toLowerCase())))
                .limit(5).toList()) {
            add(results, "ASN", a.getNumber(),
                    a.getDepositor().getName() + " · " + a.getStatus().name(),
                    "/inbound/asns?number=" + a.getNumber());
            if (results.size() >= 25) return results;
        }
        for (DepositorEntity d : depositors.findAll().stream()
                .filter(d -> d.getName().toLowerCase().contains(q.toLowerCase())
                        || d.getTaxId().contains(q))
                .limit(5).toList()) {
            add(results, "DEPOSITOR", d.getName(), d.getTaxId(), "/admin/depositors?name=" + d.getName());
            if (results.size() >= 25) return results;
        }
        for (InvoiceEntity i : invoices.findAllByOrderByIdDesc().stream()
                .filter(i -> i.getNumber().toLowerCase().contains(q.toLowerCase()))
                .limit(5).toList()) {
            add(results, "INVOICE", i.getNumber(),
                    i.getDepositor().getName() + " · " + i.getStatus().name(),
                    "/billing/invoices?number=" + i.getNumber());
            if (results.size() >= 25) return results;
        }
        return results;
    }

    private void add(List<Map<String, Object>> results, String kind, String title,
                     String detail, String route) {
        Map<String, Object> row = new LinkedHashMap<String, Object>();
        row.put("kind", kind);
        row.put("title", title);
        row.put("detail", detail);
        row.put("route", route);
        results.add(row);
    }
}
