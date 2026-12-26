<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="Payments" scope="request"/>
<c:set var="adminTab" value="payments" scope="request"/>
<%@ include file="../common/header.jsp" %>

<div class="container-fluid admin-layout">
<div class="row g-0">
<%@ include file="sidebar.jsp" %>
<div class="col-12 col-lg admin-content">
<div class="container-fluid py-4 px-3 px-lg-4">
    <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-1">
        <h1 class="h3 mb-0">Payments</h1>
        <div class="no-print d-flex gap-2">
            <c:url var="csvUrl" value="/admin/reports/payments">
                <c:param name="format" value="csv"/>
                <c:param name="from" value="${range.from}"/>
                <c:param name="to" value="${range.to}"/>
                <c:param name="method" value="${method}"/>
                <c:param name="paymentStatus" value="${paymentStatus}"/>
            </c:url>
            <a href="${csvUrl}" class="btn btn-outline-success btn-sm"><i class="bi bi-filetype-csv"></i> Export CSV</a>
            <button type="button" data-action="print" class="btn btn-outline-secondary btn-sm"><i class="bi bi-printer"></i> Print</button>
        </div>
    </div>
    <p class="text-muted mb-3"><i class="bi bi-calendar3"></i> <c:out value="${range.label}"/> (by order date)</p>

    <div class="d-flex flex-wrap gap-2 mb-3 no-print" aria-label="Date range">
        <c:forEach var="_preset" items="${range.presets}">
            <c:url var="presetUrl" value="/admin/reports/payments">
                <c:param name="range" value="${_preset.key}"/>
                <c:param name="method" value="${method}"/>
                <c:param name="paymentStatus" value="${paymentStatus}"/>
            </c:url>
            <a href="${presetUrl}" class="btn btn-sm ${range.key == _preset.key ? 'btn-dark' : 'btn-outline-secondary'}">${_preset.label}</a>
        </c:forEach>
    </div>

    <form class="row g-2 align-items-end mb-4 no-print" method="get">
        <div class="col-6 col-md-3">
            <label class="form-label small" for="from">From</label>
            <input type="date" class="form-control" id="from" name="from" value="${range.from}">
        </div>
        <div class="col-6 col-md-3">
            <label class="form-label small" for="to">To</label>
            <input type="date" class="form-control" id="to" name="to" value="${range.to}">
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label small" for="method">Method</label>
            <select class="form-select" id="method" name="method">
                <option value="">All methods</option>
                <c:forEach var="_paymentMethod" items="${methods}">
                    <option value="${_paymentMethod}" ${_paymentMethod == method ? 'selected' : ''}>${_paymentMethod.label}</option>
                </c:forEach>
            </select>
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label small" for="paymentStatus">Payment</label>
            <select class="form-select" id="paymentStatus" name="paymentStatus">
                <option value="PAID" ${paymentStatus == 'PAID' ? 'selected' : ''}>Successful</option>
                <option value="PENDING" ${paymentStatus == 'PENDING' ? 'selected' : ''}>Pending</option>
                <option value="any" ${paymentStatus == 'any' ? 'selected' : ''}>All</option>
            </select>
        </div>
        <div class="col-12 col-md-2 d-flex gap-2">
            <button class="btn btn-primary flex-fill" type="submit"><i class="bi bi-funnel"></i> Filter</button>
            <a class="btn btn-outline-secondary" href="${ctx}/admin/reports/payments">Reset</a>
        </div>
    </form>

    <div class="row row-cols-1 row-cols-sm-2 row-cols-xl-4 g-3 mb-4">
        <div class="col"><div class="card shadow-sm h-100 border-success"><div class="card-body">
            <div class="text-muted small"><i class="bi bi-check-circle text-success"></i> Total received</div>
            <div class="fs-4 fw-semibold text-success"><fmt:formatNumber value="${stats.paidTotal}" type="currency" currencySymbol="₹"/></div>
            <div class="small text-muted">${stats.paidCount} successful payments</div></div></div></div>
        <div class="col"><div class="card shadow-sm h-100"><div class="card-body">
            <div class="text-muted small"><i class="bi bi-credit-card text-primary"></i> Online (Razorpay)</div>
            <div class="fs-4 fw-semibold"><fmt:formatNumber value="${stats.onlinePaidTotal}" type="currency" currencySymbol="₹"/></div>
            <div class="small text-muted">${stats.onlinePendingCount} awaiting payment</div></div></div></div>
        <div class="col"><div class="card shadow-sm h-100"><div class="card-body">
            <div class="text-muted small"><i class="bi bi-cash-coin text-success"></i> Cash collected (COD)</div>
            <div class="fs-4 fw-semibold"><fmt:formatNumber value="${stats.codPaidTotal}" type="currency" currencySymbol="₹"/></div>
            <div class="small text-muted">on delivered orders</div></div></div></div>
        <div class="col"><div class="card shadow-sm h-100 border-warning"><div class="card-body">
            <div class="text-muted small"><i class="bi bi-hourglass-split text-warning"></i> COD to collect</div>
            <div class="fs-4 fw-semibold"><fmt:formatNumber value="${stats.codPendingTotal}" type="currency" currencySymbol="₹"/></div>
            <div class="small text-muted">${stats.codPendingCount} orders not yet delivered</div></div></div></div>
    </div>

    <div class="card shadow-sm">
        <div class="table-responsive">
            <table class="table table-hover mb-0 align-middle">
                <thead class="table-light">
                <tr><th>Order</th><th>Customer</th><th>Method</th><th>Payment</th><th>Transaction</th><th>Order status</th><th class="text-end">Amount</th></tr>
                </thead>
                <tbody>
                <c:forEach var="_order" items="${payments}">
                    <tr>
                        <td>#${_order.id}<div class="small text-muted text-nowrap">${_order.orderDateFormatted}</div></td>
                        <td><c:out value="${_order.customerName}"/><div class="small text-muted"><c:out value="${_order.customerEmail}"/></div></td>
                        <td class="text-nowrap">
                            <c:choose>
                                <c:when test="${_order.cashOnDelivery}"><i class="bi bi-cash-coin text-success"></i> COD</c:when>
                                <c:otherwise><i class="bi bi-credit-card text-primary"></i> Online</c:otherwise>
                            </c:choose>
                        </td>
                        <td><span class="badge pay-${_order.paymentBadge}">${_order.paymentStatusLabel}</span>
                            <c:if test="${_order.paid}"><div class="small text-muted text-nowrap">${_order.paidAtFormatted}</div></c:if></td>
                        <td class="small"><c:out value="${empty _order.razorpayPaymentId ? '—' : _order.razorpayPaymentId}"/></td>
                        <td><span class="badge status-${_order.status}">${_order.status}</span></td>
                        <td class="text-end text-nowrap fw-semibold"><fmt:formatNumber value="${_order.totalAmount}" type="currency" currencySymbol="₹"/></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty payments}">
                    <tr><td colspan="7" class="text-center text-muted py-4">No payments for <c:out value="${range.label}"/>.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </div>
</div>

</div><%-- /.admin-content --%>
</div><%-- /.row --%>
</div><%-- /.admin-layout --%>

<%@ include file="../common/footer.jsp" %>
