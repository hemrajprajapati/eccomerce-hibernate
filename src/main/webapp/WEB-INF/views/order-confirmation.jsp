<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="Order Confirmed" scope="request"/>
<%@ include file="common/header.jsp" %>

<div class="container py-5">
    <div class="card shadow-sm mx-auto confirmation-card">
        <div class="card-body p-4 p-md-5">
            <div class="text-center mb-4">
                <c:choose>
                    <c:when test="${order.awaitingOnlinePayment}">
                        <i class="bi bi-hourglass-split text-warning confirmation-icon"></i>
                        <h1 class="h3 mt-3">Order #${order.id} is waiting for payment</h1>
                    </c:when>
                    <c:otherwise>
                        <i class="bi bi-check-circle-fill text-success confirmation-icon"></i>
                        <h1 class="h3 mt-3">Thank you! Order #${order.id} is confirmed.</h1>
                    </c:otherwise>
                </c:choose>
                <p class="text-muted mb-0">Placed on ${order.orderDateFormatted}. Status:
                    <span class="badge status-${order.status}">${order.status}</span></p>
            </div>

            <ul class="list-group list-group-flush mb-3">
                <c:forEach var="_orderItem" items="${order.items}">
                    <li class="list-group-item d-flex justify-content-between">
                        <span><c:out value="${_orderItem.productName}"/> &times; ${_orderItem.quantity}</span>
                        <span class="text-nowrap"><fmt:formatNumber value="${_orderItem.lineTotal}" type="currency" currencySymbol="₹"/></span>
                    </li>
                </c:forEach>
            </ul>
            <dl class="price-breakdown mb-4">
                <div class="d-flex justify-content-between"><dt class="fw-normal">Subtotal</dt>
                    <dd class="mb-1"><fmt:formatNumber value="${order.subtotal}" type="currency" currencySymbol="₹"/></dd></div>
                <div class="d-flex justify-content-between"><dt class="fw-normal">GST (${order.taxPercent}%)</dt>
                    <dd class="mb-1"><fmt:formatNumber value="${order.taxAmount}" type="currency" currencySymbol="₹"/></dd></div>
                <div class="d-flex justify-content-between"><dt class="fw-normal">Delivery</dt>
                    <dd class="mb-1">
                        <c:choose>
                            <c:when test="${order.freeDelivery}"><span class="text-success fw-semibold">FREE</span></c:when>
                            <c:otherwise><fmt:formatNumber value="${order.deliveryFee}" type="currency" currencySymbol="₹"/></c:otherwise>
                        </c:choose>
                    </dd></div>
                <hr class="my-2">
                <div class="d-flex justify-content-between total-row"><dt>Total Payable</dt>
                    <dd class="mb-0"><fmt:formatNumber value="${order.totalAmount}" type="currency" currencySymbol="₹"/></dd></div>
            </dl>

            <div class="row g-3 mb-4">
                <div class="col-md-6">
                    <div class="border rounded p-3 h-100">
                        <div class="fw-semibold mb-1"><i class="bi bi-wallet2"></i> Payment</div>
                        <div>${order.paymentMethod.label}</div>
                        <span class="badge pay-${order.paymentBadge}">${order.paymentStatusLabel}</span>
                        <c:choose>
                            <c:when test="${order.paid and not empty order.razorpayPaymentId}">
                                <div class="small text-muted mt-1">Payment ID <c:out value="${order.razorpayPaymentId}"/>,
                                    ${order.paidAtFormatted}</div>
                            </c:when>
                            <c:when test="${order.cashOnDelivery and not order.paid}">
                                <div class="small text-muted mt-1">Please keep
                                    <strong><fmt:formatNumber value="${order.totalAmount}" type="currency" currencySymbol="₹"/></strong>
                                    ready to pay the delivery partner.</div>
                            </c:when>
                        </c:choose>
                    </div>
                </div>
                <div class="col-md-6">
                    <div class="border rounded p-3 h-100">
                        <div class="fw-semibold mb-1"><i class="bi bi-geo-alt"></i> Delivering to</div>
                        <c:set var="_deliveryAddress" value="${order.deliveryAddress}"/>
                        <c:choose>
                            <c:when test="${not empty _deliveryAddress and _deliveryAddress.present}">
                                <div><c:out value="${_deliveryAddress.fullName}"/></div>
                                <div class="small"><c:out value="${_deliveryAddress.addressLine}"/>, <c:out value="${_deliveryAddress.city}"/> <c:out value="${_deliveryAddress.pincode}"/></div>
                                <div class="small text-muted">+91 <c:out value="${_deliveryAddress.phone}"/></div>
                            </c:when>
                            <c:otherwise><div class="small text-muted">No address on this order.</div></c:otherwise>
                        </c:choose>
                    </div>
                </div>
            </div>
            <c:if test="${order.awaitingOnlinePayment}">
                <div class="alert alert-warning small">
                    <i class="bi bi-info-circle"></i> Your items are reserved but this order isn't paid yet.
                    <a href="${ctx}/payment?id=${order.id}" class="alert-link">Complete payment</a>
                </div>
            </c:if>
            <c:if test="${not order.awaitingOnlinePayment and not empty order.deliveryAddress.email}">
                <p class="small text-muted text-center"><i class="bi bi-envelope-check"></i> A receipt has been sent to
                    <strong><c:out value="${order.deliveryAddress.email}"/></strong>.</p>
            </c:if>
            <div class="text-center d-flex flex-wrap justify-content-center gap-2">
                <a href="${ctx}/receipt?id=${order.id}" class="btn btn-outline-secondary"><i class="bi bi-receipt"></i> View receipt</a>
                <a href="${ctx}/my-orders" class="btn btn-outline-secondary"><i class="bi bi-bag"></i> My Orders</a>
                <a href="${ctx}/#products" class="btn btn-primary"><i class="bi bi-shop"></i> Continue shopping</a>
            </div>
        </div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
