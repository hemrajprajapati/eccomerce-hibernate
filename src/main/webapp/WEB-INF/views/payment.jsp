<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="Payment" scope="request"/>
<%@ include file="common/header.jsp" %>

<div class="container py-4">
    <nav aria-label="Checkout steps" class="mb-3">
        <ol class="breadcrumb mb-0">
            <li class="breadcrumb-item">Cart</li>
            <li class="breadcrumb-item">Order Summary</li>
            <li class="breadcrumb-item active" aria-current="page">Payment</li>
        </ol>
    </nav>

    <div class="card shadow-sm mx-auto payment-card">
        <div class="card-body p-4 p-md-5 text-center">
            <i class="bi bi-shield-lock text-primary payment-icon"></i>
            <h1 class="h4 mt-3">Pay for Order #${order.id}</h1>
            <p class="text-muted mb-1">Amount to pay</p>
            <div class="payable-amount mb-3">
                <fmt:formatNumber value="${order.totalAmount}" type="currency" currencySymbol="₹"/>
            </div>
            <p class="small text-muted">
                Your items are reserved. Delivering to
                <c:out value="${order.deliveryAddress.fullName}"/>, <c:out value="${order.deliveryAddress.city}"/>
                <c:out value="${order.deliveryAddress.pincode}"/>.
            </p>

            <c:if test="${razorpayTestMode}">
                <div class="alert alert-info small text-start">
                    <i class="bi bi-cone-striped"></i> <strong>Test mode:</strong> no real money is charged.
                    Use card <code>4111 1111 1111 1111</code> (any future expiry, any CVV, OTP of your choice)
                    or UPI ID <code>success@razorpay</code>.
                </div>
            </c:if>

            <c:if test="${not empty paymentError}">
                <div class="alert alert-danger small text-start"><i class="bi bi-exclamation-triangle"></i>
                    <c:out value="${paymentError}"/></div>
            </c:if>

            <%-- Filled by js/app.js when Razorpay reports a failed attempt. --%>
            <div class="alert alert-danger small text-start d-none" id="rzp-error" role="alert"></div>

            <c:if test="${not empty razorpayOrderId}">
                <button type="button" id="rzp-pay" class="btn btn-primary btn-lg w-100" disabled
                        data-key="<c:out value='${razorpayKeyId}'/>"
                        data-amount="${order.amountInPaise}"
                        data-currency="INR"
                        data-order-id="<c:out value='${razorpayOrderId}'/>"
                        data-name="ShopEase"
                        data-description="Order #${order.id}"
                        data-prefill-name="<c:out value='${order.deliveryAddress.fullName}'/>"
                        data-prefill-email="<c:out value='${sessionScope.user.email}'/>"
                        data-prefill-contact="<c:out value='${order.deliveryAddress.phone}'/>">
                    <span class="rzp-loading"><span class="spinner-border spinner-border-sm"></span> Loading secure checkout…</span>
                    <span class="rzp-ready d-none"><i class="bi bi-lock-fill"></i> Pay
                        <fmt:formatNumber value="${order.totalAmount}" type="currency" currencySymbol="₹"/></span>
                </button>
                <noscript><p class="small text-danger mt-2">Online payment needs JavaScript enabled.</p></noscript>

                <%-- Razorpay's success callback is posted here (js/app.js fills the three fields). --%>
                <form id="rzp-verify-form" action="${ctx}/payment" method="post" class="d-none">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <input type="hidden" name="action" value="verify">
                    <input type="hidden" name="orderId" value="${order.id}">
                    <input type="hidden" name="razorpay_order_id">
                    <input type="hidden" name="razorpay_payment_id">
                    <input type="hidden" name="razorpay_signature">
                </form>
            </c:if>
            <c:if test="${empty razorpayOrderId}">
                <a href="${ctx}/payment?id=${order.id}" class="btn btn-primary btn-lg w-100">
                    <i class="bi bi-arrow-clockwise"></i> Try again</a>
            </c:if>

            <c:if test="${codAvailable}">
                <hr class="my-4">
                <p class="small text-muted mb-2">Prefer to pay later?</p>
                <form action="${ctx}/payment" method="post">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <input type="hidden" name="action" value="cod">
                    <input type="hidden" name="orderId" value="${order.id}">
                    <button type="submit" class="btn btn-outline-success">
                        <i class="bi bi-cash-coin"></i> Pay with Cash on Delivery instead
                    </button>
                </form>
            </c:if>
        </div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
