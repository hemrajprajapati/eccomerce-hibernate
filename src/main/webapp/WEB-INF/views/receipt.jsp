<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="Payment Receipt #${order.id}" scope="request"/>
<%@ include file="common/header.jsp" %>
<c:set var="_deliveryAddress" value="${order.deliveryAddress}"/>

<div class="container py-4">
    <div class="d-flex justify-content-between align-items-center mb-3 no-print">
        <a href="${ctx}/my-orders" class="btn btn-link px-0"><i class="bi bi-arrow-left"></i> My Orders</a>
        <button type="button" data-action="print" class="btn btn-outline-secondary btn-sm"><i class="bi bi-printer"></i> Print / Save as PDF</button>
    </div>

    <div class="card shadow-sm mx-auto receipt-card">
        <div class="card-body p-4 p-md-5">
            <div class="d-flex justify-content-between align-items-start flex-wrap gap-2 mb-4">
                <div>
                    <div class="h4 mb-0"><i class="bi bi-bag-heart-fill text-primary"></i> ShopEase</div>
                    <div class="text-muted small">Payment receipt</div>
                </div>
                <div class="text-end">
                    <div class="fw-semibold">Order #${order.id}</div>
                    <div class="small text-muted">${order.orderDateFormatted}</div>
                    <span class="badge pay-${order.paymentBadge} fs-6 mt-1">${order.paymentStatusLabel}</span>
                </div>
            </div>

            <div class="row g-3 mb-4">
                <div class="col-sm-6">
                    <div class="small text-muted text-uppercase">Billed / delivered to</div>
                    <c:choose>
                        <c:when test="${not empty _deliveryAddress and _deliveryAddress.present}">
                            <div class="fw-semibold"><c:out value="${_deliveryAddress.fullName}"/></div>
                            <div class="small"><c:out value="${_deliveryAddress.addressLine}"/>, <c:out value="${_deliveryAddress.city}"/> <c:out value="${_deliveryAddress.pincode}"/></div>
                            <div class="small">+91 <c:out value="${_deliveryAddress.phone}"/></div>
                            <div class="small"><c:out value="${_deliveryAddress.email}"/></div>
                        </c:when>
                        <c:otherwise><div class="small"><c:out value="${sessionScope.user.fullName}"/></div></c:otherwise>
                    </c:choose>
                </div>
                <div class="col-sm-6">
                    <div class="small text-muted text-uppercase">Payment</div>
                    <dl class="receipt-meta mb-0">
                        <dt>Method</dt><dd>${order.paymentMethod.label}</dd>
                        <dt>Status</dt><dd>${order.paymentStatusLabel}</dd>
                        <c:if test="${order.paid}"><dt>Paid on</dt><dd>${order.paidAtFormatted}</dd></c:if>
                        <c:if test="${not empty order.razorpayPaymentId}"><dt>Transaction</dt><dd><c:out value="${order.razorpayPaymentId}"/></dd></c:if>
                        <dt>Order status</dt><dd>${order.status}</dd>
                    </dl>
                </div>
            </div>

            <div class="table-responsive">
                <table class="table align-middle">
                    <thead class="table-light"><tr><th>Item</th><th class="text-center">Qty</th><th class="text-end">Price</th><th class="text-end">Amount</th></tr></thead>
                    <tbody>
                    <c:forEach var="_orderItem" items="${order.items}">
                        <tr>
                            <td><c:out value="${_orderItem.productName}"/></td>
                            <td class="text-center">${_orderItem.quantity}</td>
                            <td class="text-end text-nowrap"><fmt:formatNumber value="${_orderItem.unitPrice}" type="currency" currencySymbol="₹"/></td>
                            <td class="text-end text-nowrap"><fmt:formatNumber value="${_orderItem.lineTotal}" type="currency" currencySymbol="₹"/></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                    <tfoot>
                    <tr><td colspan="3" class="text-end">Subtotal</td><td class="text-end"><fmt:formatNumber value="${order.subtotal}" type="currency" currencySymbol="₹"/></td></tr>
                    <tr><td colspan="3" class="text-end">GST (${order.taxPercent}%)</td><td class="text-end"><fmt:formatNumber value="${order.taxAmount}" type="currency" currencySymbol="₹"/></td></tr>
                    <tr><td colspan="3" class="text-end">Delivery</td><td class="text-end">
                        <c:choose><c:when test="${order.freeDelivery}">FREE</c:when>
                            <c:otherwise><fmt:formatNumber value="${order.deliveryFee}" type="currency" currencySymbol="₹"/></c:otherwise></c:choose></td></tr>
                    <tr class="fw-bold"><td colspan="3" class="text-end">${order.paid ? 'Amount paid' : 'Amount due'}</td>
                        <td class="text-end text-nowrap"><fmt:formatNumber value="${order.totalAmount}" type="currency" currencySymbol="₹"/></td></tr>
                    </tfoot>
                </table>
            </div>

            <c:choose>
                <c:when test="${order.paid}">
                    <p class="text-success mb-0"><i class="bi bi-check-circle-fill"></i> Payment received. Thank you for shopping with ShopEase.</p>
                </c:when>
                <c:when test="${order.awaitingOnlinePayment}">
                    <p class="mb-0 no-print"><a href="${ctx}/payment?id=${order.id}" class="btn btn-primary btn-sm">Complete payment</a></p>
                </c:when>
                <c:when test="${order.cashOnDelivery and order.status != 'CANCELLED'}">
                    <p class="mb-0"><i class="bi bi-cash-coin"></i> Please pay the amount due in cash to the delivery partner.</p>
                </c:when>
            </c:choose>
        </div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
