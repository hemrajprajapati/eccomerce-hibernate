<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="Order Report" scope="request"/>
<c:set var="adminTab" value="orders" scope="request"/>
<%@ include file="../common/header.jsp" %>
<c:set var="_queryString" value="${pageContext.request.queryString}"/>

<div class="container-fluid admin-layout">
<div class="row g-0">
<%@ include file="sidebar.jsp" %>
<div class="col-12 col-lg admin-content">
<div class="container-fluid py-4 px-3 px-lg-4">
    <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-1">
        <h1 class="h3 mb-0">Order Report</h1>
        <div class="no-print d-flex gap-2">
            <c:url var="csvUrl" value="/admin/reports/orders">
                <c:param name="format" value="csv"/>
                <c:param name="from" value="${range.from}"/>
                <c:param name="to" value="${range.to}"/>
                <c:param name="view" value="${view.key}"/>
                <c:param name="status" value="${status}"/>
            </c:url>
            <a href="${csvUrl}" class="btn btn-outline-success btn-sm"><i class="bi bi-filetype-csv"></i> Export CSV</a>
            <button type="button" data-action="print" class="btn btn-outline-secondary btn-sm"><i class="bi bi-printer"></i> Print</button>
        </div>
    </div>
    <p class="text-muted mb-3"><i class="bi bi-calendar3"></i> <c:out value="${range.label}"/>
        <c:if test="${view.key != 'all'}"> &middot; ${view.label}</c:if>
        <c:if test="${not empty status}"> &middot; ${status}</c:if></p>

    <%-- Date presets --%>
    <div class="d-flex flex-wrap gap-2 mb-3 no-print" aria-label="Date range">
        <c:forEach var="_preset" items="${range.presets}">
            <c:url var="presetUrl" value="/admin/reports/orders">
                <c:param name="range" value="${_preset.key}"/>
                <c:param name="view" value="${view.key}"/>
            </c:url>
            <a href="${presetUrl}" class="btn btn-sm ${range.key == _preset.key ? 'btn-dark' : 'btn-outline-secondary'}">${_preset.label}</a>
        </c:forEach>
    </div>

    <form class="row g-2 align-items-end mb-3 no-print" method="get">
        <input type="hidden" name="view" value="${view.key}">
        <div class="col-6 col-sm-3">
            <label class="form-label small" for="from">From</label>
            <input type="date" class="form-control" id="from" name="from" value="${range.from}">
        </div>
        <div class="col-6 col-sm-3">
            <label class="form-label small" for="to">To</label>
            <input type="date" class="form-control" id="to" name="to" value="${range.to}">
        </div>
        <div class="col-6 col-sm-3">
            <label class="form-label small" for="status">Order status</label>
            <select class="form-select" id="status" name="status">
                <option value="">All statuses</option>
                <c:forEach var="_orderStatus" items="${statuses}">
                    <option value="${_orderStatus}" ${_orderStatus == status ? 'selected' : ''}>${_orderStatus}</option>
                </c:forEach>
            </select>
        </div>
        <div class="col-6 col-sm-3 d-flex gap-2">
            <button class="btn btn-primary flex-fill" type="submit"><i class="bi bi-funnel"></i> Filter</button>
            <a class="btn btn-outline-secondary" href="${ctx}/admin/reports/orders" title="Back to today's orders">Reset</a>
        </div>
    </form>

    <%-- Quick views, with counts for the selected dates --%>
    <ul class="nav nav-pills report-views mb-4 no-print">
        <c:forEach var="_orderView" items="${views}">
            <c:url var="viewUrl" value="/admin/reports/orders">
                <c:param name="from" value="${range.from}"/>
                <c:param name="to" value="${range.to}"/>
                <c:param name="view" value="${_orderView.key}"/>
            </c:url>
            <li class="nav-item">
                <a class="nav-link ${view == _orderView ? 'active' : ''}" href="${viewUrl}">
                    <i class="bi ${_orderView.icon}"></i> ${_orderView.label}
                    <span class="badge rounded-pill ${view == _orderView ? 'text-bg-light' : 'text-bg-secondary'}">${viewCounts[_orderView.key]}</span>
                </a>
            </li>
        </c:forEach>
    </ul>

    <div class="row row-cols-2 row-cols-md-4 g-3 mb-2">
        <div class="col"><div class="card shadow-sm h-100"><div class="card-body">
            <div class="text-muted small">Orders</div><div class="fs-4 fw-semibold">${stats.count}</div>
            <div class="small text-muted">${stats.itemsSold} items sold</div></div></div></div>
        <div class="col"><div class="card shadow-sm h-100"><div class="card-body">
            <div class="text-muted small">Order value</div><div class="fs-4 fw-semibold"><fmt:formatNumber value="${stats.revenue}" type="currency" currencySymbol="₹"/></div>
            <div class="small text-muted">avg <fmt:formatNumber value="${stats.avgOrder}" type="currency" currencySymbol="₹"/></div></div></div></div>
        <div class="col"><div class="card shadow-sm h-100 border-success"><div class="card-body">
            <div class="text-muted small">Payment received</div><div class="fs-4 fw-semibold text-success"><fmt:formatNumber value="${stats.paidTotal}" type="currency" currencySymbol="₹"/></div>
            <div class="small text-muted">${stats.paidCount} paid orders</div></div></div></div>
        <div class="col"><div class="card shadow-sm h-100 border-warning"><div class="card-body">
            <div class="text-muted small">COD to collect</div><div class="fs-4 fw-semibold"><fmt:formatNumber value="${stats.codPendingTotal}" type="currency" currencySymbol="₹"/></div>
            <div class="small text-muted">${stats.codPendingCount} orders</div></div></div></div>
    </div>
    <p class="small text-muted">Order value excludes cancelled orders.</p>

    <div class="card shadow-sm">
        <div class="table-responsive">
            <table class="table table-hover mb-0">
                <thead class="table-light">
                <tr><th>#</th><th>Date</th><th>Customer</th><th>Items</th><th class="text-end">Total</th><th>Payment</th><th>Status</th></tr>
                </thead>
                <tbody>
                <c:forEach var="_order" items="${orders}">
                    <tr>
                        <td>${_order.id}</td>
                        <td class="small text-nowrap">${_order.orderDateFormatted}</td>
                        <td><c:out value="${_order.customerName}"/><div class="small text-muted"><c:out value="${_order.customerEmail}"/></div>
                            <c:if test="${not empty _order.deliveryAddress and _order.deliveryAddress.present}">
                                <div class="small text-muted" title="<c:out value='${_order.deliveryAddress.oneLine}'/>">
                                    <i class="bi bi-geo-alt"></i> <c:out value="${_order.deliveryAddress.city}"/> <c:out value="${_order.deliveryAddress.pincode}"/>,
                                    <c:out value="${_order.deliveryAddress.phone}"/></div>
                            </c:if></td>
                        <td class="small"><c:out value="${_order.itemSummary}"/></td>
                        <td class="text-end text-nowrap"><fmt:formatNumber value="${_order.totalAmount}" type="currency" currencySymbol="₹"/></td>
                        <td class="small text-nowrap">${_order.cashOnDelivery ? 'COD' : 'Online'}
                            <div><span class="badge pay-${_order.paymentBadge}">${_order.paymentStatusLabel}</span></div></td>
                        <td>
                            <c:choose>
                                <c:when test="${sessionScope.user.access['UPDATE_ORDER_STATUS'] and _order.status != 'CANCELLED'}">
                                    <span class="badge status-${_order.status} d-print-inline d-none">${_order.status}</span>
                                    <form method="post" class="no-print">
                                        <input type="hidden" name="_csrf" value="${csrfToken}">
                                        <input type="hidden" name="orderId" value="${_order.id}">
                                        <input type="hidden" name="returnQuery" value="<c:out value='${_queryString}'/>">
                                        <select name="newStatus" class="form-select form-select-sm" data-autosubmit
                                                data-confirm-on="CANCELLED"
                                                data-confirm="Cancel order #${_order.id}? Its items go back to stock and a cancelled order can't be reopened.${_order.paid ? ' This order is already PAID, so the customer must be refunded.' : ''}"
                                                aria-label="Status of order ${_order.id}">
                                            <c:forEach var="_orderStatus" items="${statuses}">
                                                <option value="${_orderStatus}" ${_orderStatus == _order.status ? 'selected' : ''}>${_orderStatus}</option>
                                            </c:forEach>
                                        </select>
                                    </form>
                                </c:when>
                                <c:otherwise>
                                    <span class="badge status-${_order.status}">${_order.status}</span>
                                </c:otherwise>
                            </c:choose>
                        </td>
                    </tr>
                </c:forEach>
                <c:if test="${empty orders}">
                    <tr><td colspan="7" class="text-center text-muted py-4">No orders for <c:out value="${range.label}"/><c:if test="${view.key != 'all'}"> in &ldquo;${view.label}&rdquo;</c:if>.</td></tr>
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
