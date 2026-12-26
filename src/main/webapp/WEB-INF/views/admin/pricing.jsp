<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%-- Admin-only: GST, delivery, Cash on Delivery and quantity limits (table pricing_settings). --%>
<c:set var="pageTitle" value="Pricing" scope="request"/>
<c:set var="adminTab" value="pricing" scope="request"/>
<%@ include file="../common/header.jsp" %>

<div class="container-fluid admin-layout">
<div class="row g-0">
<%@ include file="sidebar.jsp" %>
<div class="col-12 col-lg admin-content">
<div class="container-fluid py-4 px-3 px-lg-4">

    <div class="mb-3">
        <h1 class="h3 mb-1">Pricing</h1>
        <p class="text-muted mb-0">Changes apply immediately to every cart and new order. Orders already placed keep their amounts.</p>
    </div>

    <c:if test="${not empty errors}">
        <div class="alert alert-danger" role="alert">
            <c:forEach var="_error" items="${errors}"><div><c:out value="${_error}"/></div></c:forEach>
        </div>
    </c:if>

    <form method="post" action="${ctx}/admin/pricing">
        <input type="hidden" name="_csrf" value="${csrfToken}">
        <div class="card shadow-sm">
            <div class="card-body row g-3">
                <div class="col-md-6">
                    <label class="form-label" for="gstPercent">GST</label>
                    <div class="input-group">
                        <input class="form-control" type="number" id="gstPercent" name="gstPercent" required
                               min="0" max="100" step="0.01" value="<c:out value='${form.gstPercent}'/>">
                        <span class="input-group-text">%</span>
                    </div>
                    <div class="form-text">Added on top of the item subtotal.</div>
                </div>
                <div class="col-md-6">
                    <label class="form-label" for="deliveryFee">Delivery fee</label>
                    <div class="input-group">
                        <span class="input-group-text">₹</span>
                        <input class="form-control" type="number" id="deliveryFee" name="deliveryFee" required
                               min="0" max="99999999.99" step="0.01" value="<c:out value='${form.deliveryFee}'/>">
                    </div>
                    <div class="form-text">Enter 0 for free delivery on every order.</div>
                </div>
                <div class="col-md-6">
                    <label class="form-label" for="freeDeliveryAbove">Free delivery above</label>
                    <div class="input-group">
                        <span class="input-group-text">₹</span>
                        <input class="form-control" type="number" id="freeDeliveryAbove" name="freeDeliveryAbove" required
                               min="0" max="99999999.99" step="0.01" value="<c:out value='${form.freeDeliveryAbove}'/>">
                    </div>
                    <div class="form-text">Item subtotal, before GST.</div>
                </div>
                <div class="col-md-6">
                    <label class="form-label" for="codMaxAmount">Cash on Delivery limit</label>
                    <div class="input-group">
                        <span class="input-group-text">₹</span>
                        <input class="form-control" type="number" id="codMaxAmount" name="codMaxAmount" required
                               min="0" max="99999999.99" step="0.01" value="<c:out value='${form.codMaxAmount}'/>">
                    </div>
                    <div class="form-text">Largest order total, including GST and delivery, that can be paid in cash.</div>
                </div>
                <div class="col-md-6">
                    <label class="form-label" for="maxQtyPerItem">Maximum quantity per product</label>
                    <input class="form-control" type="number" id="maxQtyPerItem" name="maxQtyPerItem" required
                           min="1" max="999" step="1" value="<c:out value='${form.maxQtyPerItem}'/>">
                    <div class="form-text">Most units of one product in a cart.</div>
                </div>
            </div>
            <div class="card-footer bg-white text-end">
                <button type="submit" class="btn btn-primary"><i class="bi bi-check2"></i> Save pricing</button>
            </div>
        </div>
    </form>

</div>
</div><%-- /.admin-content --%>
</div><%-- /.row --%>
</div><%-- /.admin-layout --%>

<%@ include file="../common/footer.jsp" %>
