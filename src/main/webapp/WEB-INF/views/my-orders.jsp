<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="My Orders" scope="request"/>
<%@ include file="common/header.jsp" %>

<div class="container py-4">
    <h1 class="h3 mb-3"><i class="bi bi-bag"></i> My Orders &amp; Payments</h1>

    <div class="row row-cols-1 row-cols-sm-3 g-3 mb-4">
        <div class="col"><div class="card shadow-sm h-100"><div class="card-body">
            <div class="text-muted small">Orders</div><div class="fs-4 fw-semibold">${stats.count}</div></div></div></div>
        <div class="col"><div class="card shadow-sm h-100 border-success"><div class="card-body">
            <div class="text-muted small">Total paid</div>
            <div class="fs-4 fw-semibold text-success"><fmt:formatNumber value="${stats.paidTotal}" type="currency" currencySymbol="₹"/></div></div></div></div>
        <div class="col"><div class="card shadow-sm h-100 border-warning"><div class="card-body">
            <div class="text-muted small">To pay on delivery</div>
            <div class="fs-4 fw-semibold"><fmt:formatNumber value="${stats.codPendingTotal}" type="currency" currencySymbol="₹"/></div></div></div></div>
    </div>

    <c:choose>
        <c:when test="${empty orders}">
            <div class="text-center text-muted py-5">
                <i class="bi bi-bag-x fs-1"></i>
                <p class="mt-2">You haven't placed any orders yet.</p>
                <a href="${ctx}/#products" class="btn btn-primary">Start shopping</a>
            </div>
        </c:when>
        <c:otherwise>
            <div class="card shadow-sm">
                <div class="table-responsive">
                    <table class="table table-hover align-middle mb-0">
                        <thead class="table-light">
                        <tr><th>Order</th><th>Items</th><th>Payment</th><th>Status</th><th class="text-end">Amount</th><th></th></tr>
                        </thead>
                        <tbody>
                        <c:forEach var="o" items="${orders}">
                            <tr>
                                <td>#${o.id}<div class="small text-muted text-nowrap">${o.orderDateFormatted}</div></td>
                                <td class="small"><c:out value="${o.itemSummary}"/></td>
                                <td class="text-nowrap small">${o.paymentMethod.label}
                                    <div><span class="badge pay-${o.paymentBadge}">${o.paymentStatusLabel}</span></div></td>
                                <td><span class="badge status-${o.status}">${o.status}</span></td>
                                <td class="text-end text-nowrap fw-semibold"><fmt:formatNumber value="${o.totalAmount}" type="currency" currencySymbol="₹"/></td>
                                <td class="text-end text-nowrap">
                                    <c:if test="${o.awaitingOnlinePayment}">
                                        <a href="${ctx}/payment?id=${o.id}" class="btn btn-sm btn-primary">Pay now</a>
                                    </c:if>
                                    <a href="${ctx}/receipt?id=${o.id}" class="btn btn-sm btn-outline-secondary"><i class="bi bi-receipt"></i> Receipt</a>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </div>
        </c:otherwise>
    </c:choose>
</div>

<%@ include file="common/footer.jsp" %>
