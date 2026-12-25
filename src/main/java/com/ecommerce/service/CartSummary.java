package com.ecommerce.service;

import com.ecommerce.util.PricingConfig;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Cart / Order Summary DTO (all amounts BigDecimal, 2 decimals, HALF_UP):
 * lines, item subtotal, GST, delivery fee and the final payable amount.
 */
public final class CartSummary {

    /** One product line, priced at the product's current price. */
    public record Line(long productId, String name, String imageUrl, BigDecimal unitPrice, int quantity,
                       int stockQuantity) {

        public BigDecimal getLineTotal() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        }

        /** True if the requested quantity is still available. */
        public boolean isAvailable() {
            return quantity <= stockQuantity;
        }

        public boolean isAtStockLimit() {
            return quantity >= Math.min(stockQuantity, PricingConfig.MAX_QTY_PER_ITEM);
        }

        // JSP-friendly getters (EL 4 does not read record accessors)
        public long getProductId() { return productId; }
        public String getName() { return name; }
        public String getImageUrl() { return imageUrl; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public int getQuantity() { return quantity; }
        public int getStockQuantity() { return stockQuantity; }
    }

    private final List<Line> lines;
    private final BigDecimal subtotal;
    private final BigDecimal taxRate;
    private final BigDecimal taxAmount;
    private final BigDecimal deliveryFee;
    private final BigDecimal total;
    private final int itemCount;

    private CartSummary(List<Line> lines) {
        this.lines = List.copyOf(lines);
        BigDecimal sub = BigDecimal.ZERO;
        int count = 0;
        for (Line l : lines) {
            sub = sub.add(l.getLineTotal());
            count += l.quantity();
        }
        this.subtotal = sub.setScale(2, RoundingMode.HALF_UP);
        this.itemCount = count;
        this.taxRate = PricingConfig.GST_RATE;
        this.taxAmount = subtotal.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        boolean free = lines.isEmpty() || subtotal.compareTo(PricingConfig.FREE_DELIVERY_ABOVE) > 0;
        this.deliveryFee = (free ? BigDecimal.ZERO : PricingConfig.DELIVERY_FEE).setScale(2, RoundingMode.HALF_UP);
        this.total = subtotal.add(taxAmount).add(deliveryFee);
    }

    public static CartSummary of(List<Line> lines) {
        return new CartSummary(lines);
    }

    public List<Line> getLines() { return lines; }
    public boolean isEmpty() { return lines.isEmpty(); }
    public int getItemCount() { return itemCount; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTaxRate() { return taxRate; }
    public BigDecimal getTaxPercent() { return taxRate.movePointRight(2).stripTrailingZeros(); }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    /** Use this in JSP rather than "deliveryFee == 0": EL compares BigDecimals with equals(), where 0.00 != 0. */
    public boolean isFreeDelivery() { return deliveryFee.signum() == 0; }
    /** Cash on Delivery is offered only up to PricingConfig.COD_MAX_AMOUNT. */
    public boolean isCodAvailable() { return total.compareTo(PricingConfig.COD_MAX_AMOUNT) <= 0; }
    public BigDecimal getCodMaxAmount() { return PricingConfig.COD_MAX_AMOUNT; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getFreeDeliveryAbove() { return PricingConfig.FREE_DELIVERY_ABOVE; }

    /** How much more to spend for free delivery (0 when already free). */
    public BigDecimal getAmountForFreeDelivery() {
        if (isFreeDelivery()) return BigDecimal.ZERO;
        return PricingConfig.FREE_DELIVERY_ABOVE.subtract(subtotal).add(new BigDecimal("0.01")).max(BigDecimal.ZERO);
    }

    /** Lines whose quantity exceeds the available stock. */
    public List<Line> getUnavailableLines() {
        return lines.stream().filter(l -> !l.isAvailable()).toList();
    }
}
