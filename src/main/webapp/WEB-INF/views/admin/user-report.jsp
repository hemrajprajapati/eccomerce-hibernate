<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="User Report" scope="request"/>
<c:set var="adminTab" value="users" scope="request"/>
<%@ include file="../common/header.jsp" %>
<c:set var="_queryString" value="${pageContext.request.queryString}"/>

<div class="container-fluid admin-layout">
<div class="row g-0">
<%@ include file="sidebar.jsp" %>
<div class="col-12 col-lg admin-content">
<div class="container-fluid py-4 px-3 px-lg-4">
    <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <h1 class="h3 mb-0">User Report</h1>
        <div class="no-print d-flex gap-2">
            <c:url var="csvUrl" value="/admin/reports/users">
                <c:param name="format" value="csv"/>
                <c:param name="q" value="${q}"/>
                <c:param name="userType" value="${userType}"/>
                <c:param name="from" value="${from}"/>
                <c:param name="to" value="${to}"/>
            </c:url>
            <a href="${csvUrl}" class="btn btn-outline-success btn-sm"><i class="bi bi-filetype-csv"></i> Export CSV</a>
            <button type="button" data-action="print" class="btn btn-outline-secondary btn-sm"><i class="bi bi-printer"></i> Print</button>
        </div>
    </div>

    <form class="row g-2 align-items-end mb-4 no-print" method="get">
        <div class="col-12 col-md-3">
            <label class="form-label small" for="q">Search</label>
            <input type="search" class="form-control" id="q" name="q" placeholder="Name or email" value="<c:out value='${q}'/>">
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label small" for="userType">User type</label>
            <select class="form-select" id="userType" name="userType">
                <option value="">All types</option>
                <c:forEach var="_userType" items="${userTypes}">
                    <option value="${_userType}" ${_userType == userType ? 'selected' : ''}>${_userType.label}</option>
                </c:forEach>
            </select>
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label small" for="from">Registered from</label>
            <input type="date" class="form-control" id="from" name="from" value="${from}">
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label small" for="to">Registered to</label>
            <input type="date" class="form-control" id="to" name="to" value="${to}">
        </div>
        <div class="col-6 col-md-3 d-flex gap-2">
            <button class="btn btn-primary flex-fill" type="submit"><i class="bi bi-funnel"></i> Filter</button>
            <a class="btn btn-outline-secondary" href="${ctx}/admin/reports/users">Reset</a>
        </div>
    </form>

    <div class="row row-cols-2 row-cols-md-3 row-cols-xl-5 g-3 mb-4">
        <div class="col"><div class="card shadow-sm"><div class="card-body">
            <div class="text-muted small">End users</div><div class="fs-4 fw-semibold">${endUserTotal}</div></div></div></div>
        <div class="col"><div class="card shadow-sm"><div class="card-body">
            <div class="text-muted small">Staff</div><div class="fs-4 fw-semibold">${staffTotal}</div></div></div></div>
        <div class="col"><div class="card shadow-sm"><div class="card-body">
            <div class="text-muted small">Admins</div><div class="fs-4 fw-semibold">${adminTotal}</div></div></div></div>
        <div class="col"><div class="card shadow-sm"><div class="card-body">
            <div class="text-muted small">Users who ordered</div><div class="fs-4 fw-semibold">${buyers}</div></div></div></div>
        <div class="col"><div class="card shadow-sm"><div class="card-body">
            <div class="text-muted small">Total spent</div><div class="fs-4 fw-semibold"><fmt:formatNumber value="${totalSpent}" type="currency" currencySymbol="₹"/></div></div></div></div>
    </div>
    <p class="small text-muted">Orders and spend exclude cancelled orders.</p>

    <div class="card shadow-sm">
        <div class="table-responsive">
            <table class="table table-hover mb-0">
                <thead class="table-light">
                <tr><th>#</th><th>Name</th><th>Email</th><th>Registered</th><th class="text-end">Orders</th><th class="text-end">Total spent</th><th>User type</th></tr>
                </thead>
                <tbody>
                <c:forEach var="_userReportRow" items="${rows}">
                    <tr>
                        <td>${_userReportRow.id}</td>
                        <td><c:out value="${_userReportRow.fullName}"/></td>
                        <td><c:out value="${_userReportRow.email}"/></td>
                        <td class="small text-nowrap">${_userReportRow.createdAtFormatted}</td>
                        <td class="text-end">${_userReportRow.orderCount}</td>
                        <td class="text-end"><fmt:formatNumber value="${_userReportRow.totalSpent}" type="currency" currencySymbol="₹"/></td>
                        <td>
                            <c:choose>
                                <c:when test="${_userReportRow.id == sessionScope.user.id}">
                                    <span class="badge user-type-badge user-type-${_userReportRow.userType}">${_userReportRow.userType.label} (you)</span>
                                </c:when>
                                <c:when test="${not sessionScope.user.access['MANAGE_STAFF']}">
                                    <span class="badge user-type-badge user-type-${_userReportRow.userType}">${_userReportRow.userType.label}</span>
                                </c:when>
                                <c:otherwise>
                                    <span class="badge user-type-badge user-type-${_userReportRow.userType} d-print-inline d-none">${_userReportRow.userType.label}</span>
                                    <form method="post" class="no-print">
                                        <input type="hidden" name="_csrf" value="${csrfToken}">
                                        <input type="hidden" name="userId" value="${_userReportRow.id}">
                                        <input type="hidden" name="returnQuery" value="<c:out value='${_queryString}'/>">
                                        <select name="newUserType" class="form-select form-select-sm" data-autosubmit
                                                aria-label="User type of user ${_userReportRow.id}">
                                            <c:forEach var="_userType" items="${userTypes}">
                                                <option value="${_userType}" ${_userType == _userReportRow.userType ? 'selected' : ''}>${_userType.label}</option>
                                            </c:forEach>
                                        </select>
                                    </form>
                                </c:otherwise>
                            </c:choose>
                        </td>
                    </tr>
                </c:forEach>
                <c:if test="${empty rows}">
                    <tr><td colspan="7" class="text-center text-muted py-4">No users match these filters.</td></tr>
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
