<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="Your Cart" scope="request"/>
<%@ include file="common/header.jsp" %>

<div class="container py-4">
    <h1 class="h3 mb-4"><i class="bi bi-cart3"></i> Your Cart</h1>

    <c:choose>
        <c:when test="${empty summary.lines}">
            <div class="card shadow-sm text-center py-5">
                <div class="card-body">
                    <i class="bi bi-cart-x empty-cart-icon text-muted"></i>
                    <p class="lead mt-3">Your cart is empty.</p>
                    <a href="${ctx}/#products" class="btn btn-primary"><i class="bi bi-shop"></i> Continue shopping</a>
                </div>
            </div>
        </c:when>
        <c:otherwise>
            <div class="row g-4">
                <%-- Items --%>
                <div class="col-lg-8">
                    <div class="card shadow-sm">
                        <ul class="list-group list-group-flush">
                            <c:forEach var="_cartLine" items="${summary.lines}">
                                <li class="list-group-item py-3">
                                    <div class="d-flex gap-3 align-items-start">
                                        <img src="<c:out value='${_cartLine.imageUrl}'/>" alt="" class="cart-thumb rounded">
                                        <div class="flex-grow-1">
                                            <div class="d-flex flex-wrap justify-content-between gap-2">
                                                <div>
                                                    <div class="fw-semibold"><c:out value="${_cartLine.name}"/></div>
                                                    <div class="small text-muted">
                                                        <fmt:formatNumber value="${_cartLine.unitPrice}" type="currency" currencySymbol="₹"/> each
                                                    </div>
                                                    <c:if test="${not _cartLine.available}">
                                                        <div class="small text-danger mt-1">
                                                            <i class="bi bi-exclamation-circle"></i>
                                                            ${_cartLine.stockQuantity == 0 ? 'Out of stock. Please remove it.' : 'Only '.concat(_cartLine.stockQuantity).concat(' left. Please reduce the quantity.')}
                                                        </div>
                                                    </c:if>
                                                </div>
                                                <div class="fw-semibold text-nowrap">
                                                    <fmt:formatNumber value="${_cartLine.lineTotal}" type="currency" currencySymbol="₹"/>
                                                </div>
                                            </div>

                                            <div class="d-flex flex-wrap align-items-center gap-2 mt-2">
                                                <div class="input-group input-group-sm qty-stepper" role="group" aria-label="Quantity of ${_cartLine.name}">
                                                    <form action="${ctx}/cart" method="post">
                                                        <input type="hidden" name="_csrf" value="${csrfToken}">
                                                        <input type="hidden" name="action" value="update">
                                                        <input type="hidden" name="productId" value="${_cartLine.productId}">
                                                        <input type="hidden" name="op" value="dec">
                                                        <button class="btn btn-outline-secondary" type="submit"
                                                                aria-label="Decrease quantity of ${_cartLine.name}"><i class="bi bi-dash-lg"></i></button>
                                                    </form>
                                                    <span class="input-group-text qty-value" aria-live="polite">${_cartLine.quantity}</span>
                                                    <form action="${ctx}/cart" method="post">
                                                        <input type="hidden" name="_csrf" value="${csrfToken}">
                                                        <input type="hidden" name="action" value="update">
                                                        <input type="hidden" name="productId" value="${_cartLine.productId}">
                                                        <input type="hidden" name="op" value="inc">
                                                        <button class="btn btn-outline-secondary" type="submit" ${_cartLine.atStockLimit ? 'disabled' : ''}
                                                                aria-label="Increase quantity of ${_cartLine.name}"><i class="bi bi-plus-lg"></i></button>
                                                    </form>
                                                </div>
                                                <form action="${ctx}/cart" method="post">
                                                    <input type="hidden" name="_csrf" value="${csrfToken}">
                                                    <input type="hidden" name="action" value="remove">
                                                    <input type="hidden" name="productId" value="${_cartLine.productId}">
                                                    <button class="btn btn-sm btn-link text-danger" type="submit">
                                                        <i class="bi bi-trash"></i> Remove
                                                    </button>
                                                </form>
                                            </div>
                                        </div>
                                    </div>
                                </li>
                            </c:forEach>
                        </ul>
                    </div>
                    <a href="${ctx}/#products" class="btn btn-link mt-2 px-0"><i class="bi bi-arrow-left"></i> Continue shopping</a>
                </div>

                <%-- Cart Summary --%>
                <div class="col-lg-4">
                    <div class="card shadow-sm summary-card">
                        <div class="card-header bg-white fw-semibold">Cart Summary</div>
                        <div class="card-body">
                            <%@ include file="common/price-breakdown.jsp" %>
                            <c:if test="${not summary.freeDelivery}">
                                <div class="alert alert-info small py-2 mt-3 mb-0">
                                    <i class="bi bi-truck"></i> Add
                                    <fmt:formatNumber value="${summary.amountForFreeDelivery}" type="currency" currencySymbol="₹"/>
                                    more for free delivery.
                                </div>
                            </c:if>
                        </div>
                        <div class="card-footer bg-white">
                            <a href="${ctx}/checkout-summary" class="btn btn-primary w-100">
                                Proceed to Order Summary <i class="bi bi-arrow-right"></i>
                            </a>
                            <c:if test="${empty sessionScope.user}">
                                <p class="small text-muted text-center mt-2 mb-0">You'll be asked to log in. Your cart is kept.</p>
                            </c:if>
                        </div>
                    </div>
                </div>
            </div>
        </c:otherwise>
    </c:choose>
</div>

<%@ include file="common/footer.jsp" %>
