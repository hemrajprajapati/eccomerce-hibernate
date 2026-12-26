<%@ page contentType="text/html;charset=UTF-8" %>
<%-- Itemized charges for ${summary} (a CartResponseDto). Used by cart.jsp and order-summary.jsp. --%>
<dl class="price-breakdown mb-0">
    <div class="d-flex justify-content-between">
        <dt class="fw-normal">Items (${summary.itemCount})</dt>
        <dd class="mb-1"><fmt:formatNumber value="${summary.subtotal}" type="currency" currencySymbol="₹"/></dd>
    </div>
    <div class="d-flex justify-content-between">
        <dt class="fw-normal">GST (${summary.taxPercent}%)</dt>
        <dd class="mb-1"><fmt:formatNumber value="${summary.taxAmount}" type="currency" currencySymbol="₹"/></dd>
    </div>
    <div class="d-flex justify-content-between">
        <dt class="fw-normal">Delivery</dt>
        <dd class="mb-1">
            <c:choose>
                <c:when test="${summary.freeDelivery}"><span class="text-success fw-semibold">FREE</span></c:when>
                <c:otherwise><fmt:formatNumber value="${summary.deliveryFee}" type="currency" currencySymbol="₹"/></c:otherwise>
            </c:choose>
        </dd>
    </div>
    <hr class="my-2">
    <div class="d-flex justify-content-between total-row">
        <dt>Total Payable</dt>
        <dd class="mb-0"><fmt:formatNumber value="${summary.total}" type="currency" currencySymbol="₹"/></dd>
    </div>
</dl>
<p class="small text-muted mt-2 mb-0">Free delivery on orders above
    <fmt:formatNumber value="${summary.freeDeliveryAbove}" type="currency" currencySymbol="₹" maxFractionDigits="0"/>.</p>
