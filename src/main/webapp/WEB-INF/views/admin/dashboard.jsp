<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="Admin Dashboard" scope="request"/>
<c:set var="adminTab" value="dashboard" scope="request"/>
<%@ include file="../common/header.jsp" %>

<div class="container-fluid admin-layout">
<div class="row g-0">
<%@ include file="sidebar.jsp" %>
<div class="col-12 col-lg admin-content">
<div class="container-fluid py-4 px-3 px-lg-4">
    <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-1">
        <h1 class="h3 mb-0">Admin Dashboard</h1>
    </div>
    <p class="text-muted mb-3"><i class="bi bi-calendar3"></i> <c:out value="${range.label}"/>
        <c:if test="${not empty method}"> &middot; ${method.label} only</c:if></p>

    <%-- Filters: date presets, custom dates and payment method --%>
    <div class="card shadow-sm mb-4 no-print">
        <div class="card-body">
            <div class="d-flex flex-wrap gap-2 mb-3" aria-label="Date range">
                <c:forEach var="_preset" items="${range.presets}">
                    <c:url var="presetUrl" value="/admin">
                        <c:param name="range" value="${_preset.key}"/>
                        <c:param name="method" value="${method}"/>
                    </c:url>
                    <a href="${presetUrl}" class="btn btn-sm ${range.key == _preset.key ? 'btn-dark' : 'btn-outline-secondary'}">${_preset.label}</a>
                </c:forEach>
            </div>
            <form class="row g-2 align-items-end" method="get">
                <div class="col-6 col-md-3">
                    <label class="form-label small" for="from">From</label>
                    <input type="date" class="form-control form-control-sm" id="from" name="from" value="${range.from}">
                </div>
                <div class="col-6 col-md-3">
                    <label class="form-label small" for="to">To</label>
                    <input type="date" class="form-control form-control-sm" id="to" name="to" value="${range.to}">
                </div>
                <div class="col-8 col-md-3">
                    <label class="form-label small" for="method">Payment method</label>
                    <select class="form-select form-select-sm" id="method" name="method">
                        <option value="">All methods</option>
                        <c:forEach var="_paymentMethod" items="${methods}">
                            <option value="${_paymentMethod}" ${_paymentMethod == method ? 'selected' : ''}>${_paymentMethod.label}</option>
                        </c:forEach>
                    </select>
                </div>
                <div class="col-4 col-md-3 d-flex gap-2">
                    <button class="btn btn-primary btn-sm flex-fill" type="submit"><i class="bi bi-funnel"></i> Apply</button>
                    <a class="btn btn-outline-secondary btn-sm" href="${ctx}/admin">Reset</a>
                </div>
            </form>
        </div>
    </div>

    <div class="row row-cols-1 row-cols-sm-2 row-cols-xl-4 g-3 mb-3">
        <div class="col">
            <div class="card stat-card h-100 shadow-sm">
                <div class="card-body d-flex justify-content-between">
                    <div>
                        <div class="text-muted small">Order value</div>
                        <div class="stat-value"><fmt:formatNumber value="${stats.revenue}" type="currency" currencySymbol="₹"/></div>
                        <div class="small text-muted">excludes cancelled orders</div>
                    </div>
                    <i class="bi bi-currency-rupee stat-icon text-primary"></i>
                </div>
            </div>
        </div>
        <div class="col">
            <div class="card stat-card h-100 shadow-sm">
                <div class="card-body d-flex justify-content-between">
                    <div>
                        <div class="text-muted small">Orders</div>
                        <div class="stat-value">${stats.count}</div>
                        <div class="small text-muted">${stats.statusCounts['PENDING']} pending &middot; ${stats.statusCounts['CANCELLED']} cancelled</div>
                    </div>
                    <i class="bi bi-receipt stat-icon text-primary"></i>
                </div>
            </div>
        </div>
        <div class="col">
            <c:url var="paidUrl" value="/admin/reports/payments">
                <c:param name="from" value="${range.from}"/><c:param name="to" value="${range.to}"/>
                <c:param name="method" value="${method}"/><c:param name="paymentStatus" value="PAID"/>
            </c:url>
            <a href="${paidUrl}" class="card stat-card h-100 shadow-sm border-success text-decoration-none text-reset">
                <div class="card-body d-flex justify-content-between">
                    <div>
                        <div class="text-muted small">Payments received</div>
                        <div class="stat-value text-success"><fmt:formatNumber value="${stats.paidTotal}" type="currency" currencySymbol="₹"/></div>
                        <div class="small text-muted">Online <fmt:formatNumber value="${stats.onlinePaidTotal}" type="currency" currencySymbol="₹"/>
                            &middot; COD <fmt:formatNumber value="${stats.codPaidTotal}" type="currency" currencySymbol="₹"/></div>
                    </div>
                    <i class="bi bi-check-circle stat-icon text-success"></i>
                </div>
            </a>
        </div>
        <div class="col">
            <c:url var="codUrl" value="/admin/reports/orders">
                <c:param name="from" value="${range.from}"/><c:param name="to" value="${range.to}"/><c:param name="view" value="cod"/>
            </c:url>
            <a href="${codUrl}" class="card stat-card h-100 shadow-sm border-warning text-decoration-none text-reset">
                <div class="card-body d-flex justify-content-between">
                    <div>
                        <div class="text-muted small">COD to collect</div>
                        <div class="stat-value"><fmt:formatNumber value="${stats.codPendingTotal}" type="currency" currencySymbol="₹"/></div>
                        <div class="small text-muted">${stats.codPendingCount} orders &middot; ${stats.onlinePendingCount} online unpaid</div>
                    </div>
                    <i class="bi bi-cash-coin stat-icon text-warning"></i>
                </div>
            </a>
        </div>
    </div>

    <div class="row row-cols-1 row-cols-sm-2 g-3 mb-4">
        <div class="col">
            <div class="card stat-card h-100 shadow-sm">
                <div class="card-body d-flex justify-content-between">
                    <div>
                        <div class="text-muted small">End Users</div>
                        <div class="stat-value">${endUserCount}</div>
                        <div class="small text-muted">${newUsers7d} new in last 7 days &middot; ${staffCount} staff &middot; ${adminCount} admin(s)</div>
                    </div>
                    <i class="bi bi-people stat-icon text-info"></i>
                </div>
            </div>
        </div>
        <div class="col">
            <div class="card stat-card h-100 shadow-sm">
                <div class="card-body d-flex justify-content-between">
                    <div>
                        <div class="text-muted small">Products</div>
                        <div class="stat-value">${productCount}</div>
                        <div class="small text-muted">in catalogue</div>
                    </div>
                    <i class="bi bi-box-seam stat-icon text-warning"></i>
                </div>
            </div>
        </div>
    </div>

    <div class="card shadow-sm mb-4">
        <div class="card-header bg-white fw-semibold">Orders by status</div>
        <div class="card-body d-flex flex-wrap gap-2">
            <c:forEach var="_statusCount" items="${stats.statusCounts}">
                <c:url var="statusUrl" value="/admin/reports/orders">
                    <c:param name="from" value="${range.from}"/><c:param name="to" value="${range.to}"/><c:param name="status" value="${_statusCount.key}"/>
                </c:url>
                <a class="badge rounded-pill status-${_statusCount.key} text-decoration-none fs-6 fw-normal px-3 py-2"
                   href="${statusUrl}">${_statusCount.key}: ${_statusCount.value}</a>
            </c:forEach>
        </div>
    </div>

    <div class="row g-4">
        <div class="col-lg-7">
            <div class="card shadow-sm h-100">
                <div class="card-header bg-white d-flex justify-content-between align-items-center">
                    <span class="fw-semibold">Latest orders</span>
                    <c:url var="allUrl" value="/admin/reports/orders"><c:param name="from" value="${range.from}"/><c:param name="to" value="${range.to}"/></c:url>
                    <a href="${allUrl}" class="small">Full order report &rarr;</a>
                </div>
                <div class="table-responsive">
                    <table class="table table-hover mb-0">
                        <thead class="table-light"><tr><th>#</th><th>Customer</th><th>Date</th><th>Payment</th><th>Status</th><th class="text-end">Total</th></tr></thead>
                        <tbody>
                        <c:forEach var="_order" items="${recentOrders}">
                            <tr>
                                <td>${_order.id}</td>
                                <td><c:out value="${_order.customerName}"/></td>
                                <td class="small">${_order.orderDateFormatted}</td>
                                <td class="small text-nowrap">${_order.cashOnDelivery ? 'COD' : 'Online'}
                                    <span class="badge pay-${_order.paymentBadge}">${_order.paymentStatusLabel}</span></td>
                                <td><span class="badge status-${_order.status}">${_order.status}</span></td>
                                <td class="text-end"><fmt:formatNumber value="${_order.totalAmount}" type="currency" currencySymbol="₹"/></td>
                            </tr>
                        </c:forEach>
                        <c:if test="${empty recentOrders}">
                            <tr><td colspan="6" class="text-muted text-center py-4">No orders for <c:out value="${range.label}"/>.</td></tr>
                        </c:if>
                        </tbody>
                    </table>
                </div>
            </div>
        </div>
        <div class="col-lg-5">
            <div class="card shadow-sm h-100">
                <div class="card-header bg-white d-flex justify-content-between align-items-center">
                    <span class="fw-semibold">Newest users</span>
                    <a href="${ctx}/admin/reports/users" class="small">Full user report &rarr;</a>
                </div>
                <ul class="list-group list-group-flush">
                    <c:forEach var="_user" items="${recentUsers}">
                        <li class="list-group-item d-flex justify-content-between align-items-center">
                            <div>
                                <div><c:out value="${_user.fullName}"/></div>
                                <div class="small text-muted"><c:out value="${_user.email}"/></div>
                            </div>
                            <span class="badge user-type-badge user-type-${_user.userType}">${_user.userType.label}</span>
                        </li>
                    </c:forEach>
                </ul>
            </div>
        </div>
    </div>
</div>

</div><%-- /.admin-content --%>
</div><%-- /.row --%>
</div><%-- /.admin-layout --%>

<%@ include file="../common/footer.jsp" %>
