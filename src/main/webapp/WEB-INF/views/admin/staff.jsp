<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%-- Admin: all staff.  Sales Manager: "My Team" (only the Employees they supervise). --%>
<c:set var="pageTitle" value="${isStaffAdmin ? 'Staff' : 'My Team'}" scope="request"/>
<c:set var="adminTab" value="staff" scope="request"/>
<%@ include file="../common/header.jsp" %>

<div class="container-fluid admin-layout">
<div class="row g-0">
<%@ include file="sidebar.jsp" %>
<div class="col-12 col-lg admin-content">
<div class="container-fluid py-4 px-3 px-lg-4">

    <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <h1 class="h3 mb-0">${isStaffAdmin ? 'Staff' : 'My Team'}</h1>
        <span class="text-muted small">${staff.size()} ${isStaffAdmin ? 'staff member(s)' : 'employee(s) reporting to you'}</span>
    </div>

    <%-- Create --%>
    <div class="card shadow-sm mb-4">
        <div class="card-header bg-white fw-semibold">
            <i class="bi bi-person-plus"></i> ${isStaffAdmin ? 'Add staff member' : 'Add employee'}
        </div>
        <div class="card-body">
            <c:if test="${not empty error}">
                <div class="alert alert-danger py-2"><c:out value="${error}"/></div>
            </c:if>
            <form method="post" action="${ctx}/admin/staff" class="row g-3 align-items-start" novalidate>
                <input type="hidden" name="_csrf" value="${csrfToken}">
                <input type="hidden" name="action" value="create">
                <div class="col-md-6 col-xxl-3">
                    <label for="fullName" class="form-label">Full name</label>
                    <input type="text" class="form-control" id="fullName" name="fullName" maxlength="100"
                           value="<c:out value='${fullName}'/>" required>
                </div>
                <div class="col-md-6 col-xxl-3">
                    <label for="email" class="form-label">Work email</label>
                    <input type="email" class="form-control" id="email" name="email" maxlength="150"
                           value="<c:out value='${email}'/>" required>
                </div>
                <c:choose>
                    <c:when test="${isStaffAdmin}">
                        <div class="col-md-4 col-xxl-2">
                            <label for="userType" class="form-label">User type</label>
                            <select class="form-select" id="userType" name="userType" required>
                                <option value="">Choose…</option>
                                <c:forEach var="t" items="${creatableTypes}">
                                    <option value="${t}" ${t == selectedType ? 'selected' : ''}>${t.label}</option>
                                </c:forEach>
                            </select>
                        </div>
                        <div class="col-md-4 col-xxl-2">
                            <label for="supervisorId" class="form-label">Supervisor</label>
                            <select class="form-select" id="supervisorId" name="supervisorId" aria-describedby="supervisorHelp">
                                <option value="">None</option>
                                <c:forEach var="m" items="${salesManagers}">
                                    <option value="${m.id}" ${m.id == selectedSupervisor ? 'selected' : ''}><c:out value="${m.fullName}"/></option>
                                </c:forEach>
                            </select>
                            <div id="supervisorHelp" class="form-text">Employees only; a Sales Manager.</div>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <input type="hidden" name="userType" value="EMPLOYEE">
                        <div class="col-md-4 col-xxl-2">
                            <span class="form-label d-block">User type</span>
                            <span class="badge user-type-badge user-type-EMPLOYEE mt-2">Employee</span>
                            <div class="form-text">Reporting to you</div>
                        </div>
                    </c:otherwise>
                </c:choose>
                <div class="col-md-4 col-xxl-2">
                    <label for="password" class="form-label">Temporary password</label>
                    <input type="password" class="form-control" id="password" name="password" minlength="6"
                           autocomplete="new-password" aria-describedby="passwordHelp" required>
                    <div id="passwordHelp" class="form-text">Min. 6 characters; changeable via "Forgot password".</div>
                </div>
                <div class="col-12">
                    <button type="submit" class="btn btn-primary">
                        <i class="bi bi-plus-lg"></i> ${isStaffAdmin ? 'Create staff account' : 'Create employee'}
                    </button>
                </div>
            </form>
        </div>
    </div>

    <%-- List --%>
    <div class="card shadow-sm">
                <div class="table-responsive">
                    <table class="table table-hover mb-0 staff-table">
                        <thead class="table-light">
                        <tr><th>Name</th><th>User type</th><th>Supervisor</th><th>Status</th><th>Added</th><th class="text-end">Access</th></tr>
                        </thead>
                        <tbody>
                        <c:forEach var="s" items="${staff}">
                            <tr class="${s.active ? '' : 'table-secondary'}">
                                <td>
                                    <c:out value="${s.fullName}"/>
                                    <div class="small text-muted"><c:out value="${s.email}"/></div>
                                </td>
                                <td>
                                    <c:choose>
                                        <c:when test="${isStaffAdmin}">
                                            <form method="post" action="${ctx}/admin/staff">
                                                <input type="hidden" name="_csrf" value="${csrfToken}">
                                                <input type="hidden" name="action" value="type">
                                                <input type="hidden" name="userId" value="${s.id}">
                                                <select name="userType" class="form-select form-select-sm" data-autosubmit
                                                        aria-label="User type of ${s.fullName}">
                                                    <c:forEach var="t" items="${staffTypes}">
                                                        <option value="${t}" ${t == s.userType ? 'selected' : ''}>${t.label}</option>
                                                    </c:forEach>
                                                </select>
                                            </form>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge user-type-badge user-type-${s.userType}">${s.userType.label}</span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td>
                                    <c:choose>
                                        <c:when test="${isStaffAdmin and s.userType == 'EMPLOYEE'}">
                                            <form method="post" action="${ctx}/admin/staff">
                                                <input type="hidden" name="_csrf" value="${csrfToken}">
                                                <input type="hidden" name="action" value="supervisor">
                                                <input type="hidden" name="userId" value="${s.id}">
                                                <select name="supervisorId" class="form-select form-select-sm" data-autosubmit
                                                        aria-label="Supervisor of ${s.fullName}">
                                                    <option value="">None</option>
                                                    <c:forEach var="m" items="${salesManagers}">
                                                        <option value="${m.id}" ${m.id == s.supervisor.id ? 'selected' : ''}><c:out value="${m.fullName}"/></option>
                                                    </c:forEach>
                                                </select>
                                            </form>
                                        </c:when>
                                        <c:when test="${not empty s.supervisor}"><c:out value="${s.supervisor.fullName}"/></c:when>
                                        <c:otherwise><span class="text-muted">&mdash;</span></c:otherwise>
                                    </c:choose>
                                </td>
                                <td>
                                    <span class="badge ${s.active ? 'text-bg-success' : 'text-bg-secondary'}">${s.active ? 'Active' : 'Deactivated'}</span>
                                </td>
                                <td class="small text-nowrap">${s.createdAtFormatted}</td>
                                <td class="text-end">
                                    <form method="post" action="${ctx}/admin/staff">
                                        <input type="hidden" name="_csrf" value="${csrfToken}">
                                        <input type="hidden" name="action" value="active">
                                        <input type="hidden" name="userId" value="${s.id}">
                                        <input type="hidden" name="active" value="${!s.active}">
                                        <button type="submit" class="btn btn-sm ${s.active ? 'btn-outline-danger' : 'btn-outline-success'} text-nowrap">
                                            <i class="bi ${s.active ? 'bi-person-slash' : 'bi-person-check'}"></i>
                                            ${s.active ? 'Deactivate' : 'Reactivate'}
                                        </button>
                                    </form>
                                </td>
                            </tr>
                        </c:forEach>
                        <c:if test="${empty staff}">
                            <tr><td colspan="6" class="text-center text-muted py-4">
                                ${isStaffAdmin ? 'No staff yet. Add your first staff member.' : 'No employees yet. Add your first employee.'}
                            </td></tr>
                        </c:if>
                        </tbody>
                    </table>
                </div>
            </div>

    <div class="card shadow-sm mt-4">
                <div class="card-header bg-white fw-semibold"><i class="bi bi-key"></i> What each user type can do</div>
                <ul class="list-group list-group-flush small">
                    <c:forEach var="t" items="${staffTypes}">
                        <li class="list-group-item">
                            <div class="fw-semibold mb-1">${t.label}</div>
                            <c:forEach var="p" items="${t.permissions}">
                                <span class="badge text-bg-light border me-1 mb-1">${p.label}</span>
                            </c:forEach>
                        </li>
                    </c:forEach>
                    <li class="list-group-item text-muted">
                        Admins create every staff type. Sales Managers create Employees only and supervise them.
                        <c:if test="${isStaffAdmin}"><a href="${ctx}/admin/permissions">Edit permissions</a></c:if>
                    </li>
                </ul>
            </div>

</div>
</div><%-- /.admin-content --%>
</div><%-- /.row --%>
</div><%-- /.admin-layout --%>

<%@ include file="../common/footer.jsp" %>
