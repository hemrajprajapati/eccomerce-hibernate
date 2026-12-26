package com.ecommerce.dto.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.ecommerce.models.order.CustomerOrder;
import com.ecommerce.models.order.OrderStatus;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.payment.PaymentStatus;

/** A placed order, with the customer flattened to ID, name and email. */
public final class OrderResponseDto {

    private final Long id;
    private final Long customerId;
    private final String customerName;
    private final String customerEmail;
    private final LocalDateTime orderDate;
    private final String orderDateFormatted;
    private final OrderStatus status;
    private final BigDecimal subtotal;
    private final BigDecimal taxPercent;
    private final BigDecimal taxAmount;
    private final BigDecimal deliveryFee;
    private final boolean freeDelivery;
    private final BigDecimal totalAmount;
    private final long amountInPaise;
    private final PaymentMethod paymentMethod;
    private final PaymentStatus paymentStatus;
    private final String paymentStatusLabel;
    private final String paymentBadge;
    private final boolean awaitingOnlinePayment;
    private final String razorpayOrderId;
    private final String razorpayPaymentId;
    private final LocalDateTime paidAt;
    private final String paidAtFormatted;
    private final DeliveryAddressResponseDto deliveryAddress;
    private final List<OrderItemResponseDto> items;
    private final int itemCount;
    private final String itemSummary;

    private OrderResponseDto(CustomerOrder _customerOrder) {
        this.id = _customerOrder.getId();
        this.customerId = _customerOrder.getUser().getId();
        this.customerName = _customerOrder.getUser().getFullName();
        this.customerEmail = _customerOrder.getUser().getEmail();
        this.orderDate = _customerOrder.getOrderDate();
        this.orderDateFormatted = _customerOrder.getOrderDateFormatted();
        this.status = _customerOrder.getStatus();
        this.subtotal = _customerOrder.getSubtotal();
        this.taxPercent = _customerOrder.getTaxPercent();
        this.taxAmount = _customerOrder.getTaxAmount();
        this.deliveryFee = _customerOrder.getDeliveryFee();
        this.freeDelivery = _customerOrder.isFreeDelivery();
        this.totalAmount = _customerOrder.getTotalAmount();
        this.amountInPaise = _customerOrder.getAmountInPaise();
        this.paymentMethod = _customerOrder.getPaymentMethod();
        this.paymentStatus = _customerOrder.getPaymentStatus();
        this.paymentStatusLabel = _customerOrder.getPaymentStatusLabel();
        this.paymentBadge = _customerOrder.getPaymentBadge();
        this.awaitingOnlinePayment = _customerOrder.isAwaitingOnlinePayment();
        this.razorpayOrderId = _customerOrder.getRazorpayOrderId();
        this.razorpayPaymentId = _customerOrder.getRazorpayPaymentId();
        this.paidAt = _customerOrder.getPaidAt();
        this.paidAtFormatted = _customerOrder.getPaidAtFormatted();
        this.deliveryAddress = DeliveryAddressResponseDto.fromEntity(_customerOrder.getDeliveryAddress());
        this.items = _customerOrder.getItems().stream().map(OrderItemResponseDto::fromEntity).toList();
        this.itemCount = _customerOrder.getItemCount();
        this.itemSummary = _customerOrder.getItemSummary();
    }

    /** The order's customer, items and products must be loaded, or the Hibernate session still open. */
    public static OrderResponseDto fromEntity(CustomerOrder _customerOrder) {
        return new OrderResponseDto(_customerOrder);
    }

    public Long getId() { return id; }
    public Long getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public LocalDateTime getOrderDate() { return orderDate; }
    public String getOrderDateFormatted() { return orderDateFormatted; }
    public OrderStatus getStatus() { return status; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTaxPercent() { return taxPercent; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    public boolean isFreeDelivery() { return freeDelivery; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    /** Amount in paise, as Razorpay expects. */
    public long getAmountInPaise() { return amountInPaise; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public boolean isCashOnDelivery() { return paymentMethod == PaymentMethod.COD; }
    public boolean isPaid() { return paymentStatus == PaymentStatus.PAID; }
    public String getPaymentStatusLabel() { return paymentStatusLabel; }
    /** CSS suffix for the payment badge: PAID, PENDING or NONE (cancelled and unpaid). */
    public String getPaymentBadge() { return paymentBadge; }
    public boolean isAwaitingOnlinePayment() { return awaitingOnlinePayment; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public String getPaidAtFormatted() { return paidAtFormatted; }
    public DeliveryAddressResponseDto getDeliveryAddress() { return deliveryAddress; }
    public List<OrderItemResponseDto> getItems() { return items; }
    public int getItemCount() { return itemCount; }
    public String getItemSummary() { return itemSummary; }
}
