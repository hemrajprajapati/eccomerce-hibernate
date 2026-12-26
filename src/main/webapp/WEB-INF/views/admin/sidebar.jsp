<%@ page contentType="text/html;charset=UTF-8" %>
<%--
  Admin sidebar, included by every admin page:
      <div class="container-fluid admin-layout"><div class="row g-0">
          <%@ include file="sidebar.jsp" %>
          <div class="col-12 col-lg admin-content"> ...page... </div>
      </div></div>
  Set request attribute "adminTab" (dashboard | orders | users | staff | permissions | pricing) to highlight the current page.
  Links appear only for pages the signed-in user's user_type may open (see UserType / Permission).
  Large screens: fixed sidebar. Small screens: a "Menu" bar opens it as a Bootstrap offcanvas.
--%>
<div class="col-12 col-lg-auto admin-sidebar-col no-print">
    <div class="admin-mobile-bar d-lg-none">
        <button class="btn btn-dark btn-sm" type="button" data-bs-toggle="offcanvas"
                data-bs-target="#adminSidebar" aria-controls="adminSidebar">
            <i class="bi bi-list"></i> Admin Menu
        </button>
        <span class="small text-muted"><c:out value="${pageTitle}"/></span>
    </div>

    <aside class="offcanvas-lg offcanvas-start admin-sidebar" tabindex="-1" id="adminSidebar"
           aria-labelledby="adminSidebarLabel">
        <div class="offcanvas-header">
            <h2 class="offcanvas-title h5" id="adminSidebarLabel">
                <i class="bi bi-shield-lock"></i> ${sessionScope.user.admin ? 'Admin Panel' : 'Staff Portal'}
            </h2>
            <button type="button" class="btn-close btn-close-white d-lg-none" data-bs-dismiss="offcanvas"
                    data-bs-target="#adminSidebar" aria-label="Close"></button>
        </div>
        <div class="offcanvas-body flex-column">
            <div class="admin-sidebar-heading d-none d-lg-block">
                <i class="bi bi-shield-lock"></i> ${sessionScope.user.admin ? 'Admin Panel' : 'Staff Portal'}
                <div class="admin-sidebar-role"><c:out value="${sessionScope.user.userType.label}"/></div>
            </div>
            <c:set var="can" value="${sessionScope.user.access}"/>

            <c:if test="${can['VIEW_DASHBOARD']}">
                <div class="admin-sidebar-section">Overview</div>
                <nav class="nav flex-column">
                    <a class="nav-link ${adminTab == 'dashboard' ? 'active' : ''}" href="${ctx}/admin"
                       ${adminTab == 'dashboard' ? 'aria-current="page"' : ''}>
                        <i class="bi bi-speedometer2"></i> Dashboard
                    </a>
                </nav>
            </c:if>

            <c:if test="${can['VIEW_ORDER_REPORT'] or can['VIEW_USER_REPORT']}">
                <div class="admin-sidebar-section">Reports</div>
                <nav class="nav flex-column">
                    <c:if test="${can['VIEW_ORDER_REPORT']}">
                        <a class="nav-link ${adminTab == 'orders' ? 'active' : ''}" href="${ctx}/admin/reports/orders"
                           ${adminTab == 'orders' ? 'aria-current="page"' : ''}>
                            <i class="bi bi-receipt"></i> Order Report
                        </a>
                        <a class="nav-link ${adminTab == 'payments' ? 'active' : ''}" href="${ctx}/admin/reports/payments"
                           ${adminTab == 'payments' ? 'aria-current="page"' : ''}>
                            <i class="bi bi-credit-card-2-front"></i> Payments
                        </a>
                    </c:if>
                    <c:if test="${can['VIEW_USER_REPORT']}">
                        <a class="nav-link ${adminTab == 'users' ? 'active' : ''}" href="${ctx}/admin/reports/users"
                           ${adminTab == 'users' ? 'aria-current="page"' : ''}>
                            <i class="bi bi-people"></i> User Report
                        </a>
                    </c:if>
                </nav>
            </c:if>

            <c:if test="${can['MANAGE_TEAM']}">
                <div class="admin-sidebar-section">${can['MANAGE_STAFF'] ? 'Administration' : 'Team'}</div>
                <nav class="nav flex-column">
                    <a class="nav-link ${adminTab == 'staff' ? 'active' : ''}" href="${ctx}/admin/staff"
                       ${adminTab == 'staff' ? 'aria-current="page"' : ''}>
                        <i class="bi bi-person-badge"></i> ${can['MANAGE_STAFF'] ? 'Staff' : 'My Team'}
                    </a>
                    <c:if test="${can['MANAGE_STAFF']}">
                        <a class="nav-link ${adminTab == 'permissions' ? 'active' : ''}" href="${ctx}/admin/permissions"
                           ${adminTab == 'permissions' ? 'aria-current="page"' : ''}>
                            <i class="bi bi-ui-checks-grid"></i> Permissions
                        </a>
                        <a class="nav-link ${adminTab == 'pricing' ? 'active' : ''}" href="${ctx}/admin/pricing"
                           ${adminTab == 'pricing' ? 'aria-current="page"' : ''}>
                            <i class="bi bi-tags"></i> Pricing
                        </a>
                    </c:if>
                </nav>
            </c:if>

            <div class="admin-sidebar-footer mt-auto">
                <a class="nav-link" href="${ctx}/"><i class="bi bi-shop"></i> View Store</a>
                <form action="${ctx}/logout" method="post">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <button type="submit" class="nav-link w-100 text-start">
                        <i class="bi bi-box-arrow-right"></i> Logout
                    </button>
                </form>
            </div>
        </div>
    </aside>
</div>
