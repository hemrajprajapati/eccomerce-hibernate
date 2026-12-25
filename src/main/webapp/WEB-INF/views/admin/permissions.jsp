<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%-- Admin-only: which permissions each staff user_type has (table user_type_permissions). --%>
<c:set var="pageTitle" value="Permissions" scope="request"/>
<c:set var="adminTab" value="permissions" scope="request"/>
<%@ include file="../common/header.jsp" %>

<div class="container-fluid admin-layout">
<div class="row g-0">
<%@ include file="sidebar.jsp" %>
<div class="col-12 col-lg admin-content">
<div class="container-fluid py-4 px-3 px-lg-4">

    <div class="mb-3">
        <h1 class="h3 mb-1">Permissions</h1>
        <p class="text-muted mb-0">Choose what each staff user type can do. Changes apply immediately, also to people who are already signed in.</p>
    </div>

    <form method="post" action="${ctx}/admin/permissions">
        <input type="hidden" name="_csrf" value="${csrfToken}">
        <input type="hidden" name="action" value="save">
        <div class="card shadow-sm">
            <div class="table-responsive">
                <table class="table align-middle mb-0 permission-table">
                    <thead class="table-light">
                    <tr>
                        <th scope="col">Permission</th>
                        <th scope="col" class="text-center">
                            <span class="badge user-type-badge user-type-ADMIN">Admin</span>
                        </th>
                        <c:forEach var="t" items="${staffTypes}">
                            <th scope="col" class="text-center">
                                <span class="badge user-type-badge user-type-${t}">${t.label}</span>
                            </th>
                        </c:forEach>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="p" items="${permissions}">
                        <tr>
                            <th scope="row" class="fw-normal">
                                ${p.label}
                                <c:if test="${p == 'MANAGE_STAFF'}"><div class="small text-muted">Admin only, cannot be granted</div></c:if>
                                <c:if test="${p == 'MANAGE_TEAM'}"><div class="small text-muted">Creates Employees who report to them</div></c:if>
                            </th>
                            <td class="text-center">
                                <input class="form-check-input" type="checkbox" checked disabled
                                       aria-label="Admin: ${p.label} (always on)">
                            </td>
                            <c:forEach var="t" items="${staffTypes}">
                                <td class="text-center">
                                    <c:choose>
                                        <c:when test="${p == 'MANAGE_STAFF'}">
                                            <input class="form-check-input" type="checkbox" disabled
                                                   aria-label="${t.label}: ${p.label} (admin only)">
                                        </c:when>
                                        <c:otherwise>
                                            <input class="form-check-input" type="checkbox" name="grant" value="${t}:${p}"
                                                   ${t.permissions.contains(p) ? 'checked' : ''}
                                                   aria-label="${t.label}: ${p.label}">
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                            </c:forEach>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </div>
            <div class="card-footer bg-white d-flex flex-wrap gap-2 justify-content-between align-items-center">
                <span class="small text-muted">End Users (customers) never have back-office permissions.</span>
                <button type="submit" class="btn btn-primary"><i class="bi bi-check2"></i> Save permissions</button>
            </div>
        </div>
    </form>

    <form method="post" action="${ctx}/admin/permissions" class="mt-3">
        <input type="hidden" name="_csrf" value="${csrfToken}">
        <input type="hidden" name="action" value="reset">
        <button type="submit" class="btn btn-outline-secondary btn-sm"><i class="bi bi-arrow-counterclockwise"></i> Reset to defaults</button>
    </form>

</div>
</div><%-- /.admin-content --%>
</div><%-- /.row --%>
</div><%-- /.admin-layout --%>

<%@ include file="../common/footer.jsp" %>
