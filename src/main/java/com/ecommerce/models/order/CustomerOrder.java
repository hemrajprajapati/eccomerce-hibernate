package com.ecommerce.models.order;

import com.ecommerce.models.common.BaseEntity;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.payment.PaymentStatus;
import com.ecommerce.models.product.Product;
import com.ecommerce.models.auth.User;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import jakarta.persistence.*;

/** A customer order. Named CustomerOrder because ORDER is a reserved word in SQL/HQL. */
@Entity(name = "CustomerOrder")
@Table(name = "orders")
public class CustomerOrder extends BaseEntity {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "order_date", nullable = false)
    private LocalDateTime orderDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.PENDING;

    /** Sum of the item lines, before tax and delivery. */
    @Column(nullable = false, precision = 12, scale = 2)
    @org.hibernate.annotations.ColumnDefault("0")
    private BigDecimal subtotal = BigDecimal.ZERO;

    /** GST rate applied, e.g. 0.1800 for 18%. */
    @Column(name = "tax_rate", nullable = false, precision = 5, scale = 4)
    @org.hibernate.annotations.ColumnDefault("0")
    private BigDecimal taxRate = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false, precision = 12, scale = 2)
    @org.hibernate.annotations.ColumnDefault("0")
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "delivery_fee", nullable = false, precision = 10, scale = 2)
    @org.hibernate.annotations.ColumnDefault("0")
    private BigDecimal deliveryFee = BigDecimal.ZERO;

    /** Final payable amount: subtotal + tax + delivery. */
    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    @org.hibernate.annotations.ColumnDefault("'COD'")
    private PaymentMethod paymentMethod = PaymentMethod.COD;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 20)
    @org.hibernate.annotations.ColumnDefault("'PENDING'")
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Embedded
    private DeliveryAddress deliveryAddress;

    /** Razorpay's order id (order_...), created when the customer opens the payment page. */
    @Column(name = "razorpay_order_id", length = 40, unique = true)
    private String razorpayOrderId;

    /** Razorpay's payment id (pay_...), stored once the payment signature is verified. */
    @Column(name = "razorpay_payment_id", length = 40)
    private String razorpayPaymentId;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    public CustomerOrder() {
    }

    public CustomerOrder(User _user) {
        this.user = _user;
    }

    @PrePersist
    void onCreate() {
        if (orderDate == null) {
            orderDate = LocalDateTime.now();
        }
    }

    /** Adds a line at the given (locked-in) unit price. */
    public void addItem(Product product, int quantity, BigDecimal unitPrice) {
        items.add(new OrderItem(this, product, quantity, unitPrice));
    }

    /** Stores the final charges computed for the order summary. */
    public void setCharges(BigDecimal subtotal, BigDecimal taxRate, BigDecimal taxAmount,
                           BigDecimal deliveryFee, BigDecimal totalAmount) {
        this.subtotal = subtotal;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.deliveryFee = deliveryFee;
        this.totalAmount = totalAmount;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public LocalDateTime getOrderDate() { return orderDate; }
    public String getOrderDateFormatted() { return orderDate == null ? "" : orderDate.format(DISPLAY); }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTaxRate() { return taxRate; }
    public BigDecimal getTaxPercent() { return taxRate.movePointRight(2).stripTrailingZeros(); }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    public boolean isFreeDelivery() { return deliveryFee.signum() == 0; }
    public List<OrderItem> getItems() { return items; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(PaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(PaymentStatus paymentStatus) { this.paymentStatus = paymentStatus; }
    public boolean isCashOnDelivery() { return paymentMethod == PaymentMethod.COD; }
    public boolean isPaid() { return paymentStatus == PaymentStatus.PAID; }
    /** "Paid", "Payment pending", or "Not paid" for a cancelled order that was never paid. */
    public String getPaymentStatusLabel() {
        return !isPaid() && status == OrderStatus.CANCELLED ? "Not paid" : paymentStatus.getLabel();
    }
    /** CSS suffix for the payment badge: PAID, PENDING or NONE (cancelled and unpaid). */
    public String getPaymentBadge() {
        return !isPaid() && status == OrderStatus.CANCELLED ? "NONE" : paymentStatus.name();
    }
    /** An online order whose payment has not gone through yet (the customer can pay or switch to COD). */
    public boolean isAwaitingOnlinePayment() {
        return paymentMethod == PaymentMethod.ONLINE && paymentStatus == PaymentStatus.PENDING
                && status != OrderStatus.CANCELLED;
    }
    /** Amount in paise, as Razorpay expects. */
    public long getAmountInPaise() { return totalAmount.movePointRight(2).longValueExact(); }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public String getPaidAtFormatted() { return paidAt == null ? "" : paidAt.format(DISPLAY); }
    public DeliveryAddress getDeliveryAddress() { return deliveryAddress; }
    public void setDeliveryAddress(DeliveryAddress deliveryAddress) { this.deliveryAddress = deliveryAddress; }

    public int getItemCount() {
        return items.stream().mapToInt(OrderItem::getQuantity).sum();
    }

    public String getItemSummary() {
        return items.stream()
                .map(_orderItem -> _orderItem.getQuantity() + " × " + _orderItem.getProduct().getName())
                .collect(Collectors.joining(", "));
    }
}
