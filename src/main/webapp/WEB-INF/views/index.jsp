<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="Home" scope="request"/>
<%@ include file="common/header.jsp" %>

<section class="hero py-5">
    <div class="container py-4 text-center text-lg-start">
        <div class="row align-items-center g-4">
            <div class="col-lg-7">
                <h1 class="display-5 fw-bold text-balance">Everything you love, delivered.</h1>
                <p class="lead mb-4">Discover quality products at great prices, with fast shipping and easy returns.</p>
                <div class="d-grid d-sm-block gap-2">
                <a href="#products" class="btn btn-light btn-lg me-sm-2">Shop Now</a>
                <c:if test="${empty sessionScope.user}">
                    <a href="${ctx}/register" class="btn btn-outline-light btn-lg">Create Account</a>
                </c:if>
                </div>
            </div>
            <div class="col-lg-5 text-center d-none d-lg-block">
                <i class="bi bi-cart4 hero-icon"></i>
            </div>
        </div>
    </div>
</section>

<section id="products" class="container py-5">
    <h2 class="mb-4">Featured Products</h2>
    <c:if test="${not empty error}">
        <div class="alert alert-warning"><c:out value="${error}"/></div>
    </c:if>
    <div class="row row-cols-1 row-cols-sm-2 row-cols-lg-3 g-4">
        <c:forEach var="_product" items="${products}">
            <div class="col" id="product-${_product.id}">
                <div class="card h-100 product-card">
                    <img src="<c:out value='${_product.imageUrl}'/>" class="card-img-top" alt="<c:out value='${_product.name}'/>">
                    <div class="card-body d-flex flex-column">
                        <h5 class="card-title"><c:out value="${_product.name}"/></h5>
                        <p class="card-text text-muted flex-grow-1"><c:out value="${_product.description}"/></p>
                        <div class="mb-2">
                            <c:choose>
                                <c:when test="${_product.stockQuantity <= 0}"><span class="badge text-bg-secondary">Out of stock</span></c:when>
                                <c:when test="${_product.stockQuantity <= 5}"><span class="badge text-bg-warning">Only ${_product.stockQuantity} left</span></c:when>
                                <c:otherwise><span class="badge text-bg-success-subtle text-success-emphasis">In stock</span></c:otherwise>
                            </c:choose>
                        </div>
                        <div class="d-flex flex-wrap justify-content-between align-items-center gap-2">
                            <span class="fs-5 fw-semibold text-primary">
                                <fmt:formatNumber value="${_product.price}" type="currency" currencySymbol="₹"/>
                            </span>
                            <form action="${ctx}/cart" method="post" class="d-flex gap-1">
                                <input type="hidden" name="_csrf" value="${csrfToken}">
                                <input type="hidden" name="action" value="add">
                                <input type="hidden" name="productId" value="${_product.id}">
                                <input type="hidden" name="returnTo" value="products">
                                <input type="number" name="quantity" value="1" min="1"
                                       max="${_product.stockQuantity < 99 ? _product.stockQuantity : 99}"
                                       class="form-control form-control-sm qty-input" aria-label="Quantity of ${_product.name}"
                                       ${_product.stockQuantity <= 0 ? 'disabled' : ''}>
                                <button class="btn btn-sm btn-primary text-nowrap" type="submit" ${_product.stockQuantity <= 0 ? 'disabled' : ''}>
                                    <i class="bi bi-cart-plus"></i> Add to Cart
                                </button>
                            </form>
                        </div>
                    </div>
                </div>
            </div>
        </c:forEach>
    </div>
    <c:if test="${empty products and empty error}">
        <p class="text-muted">No products yet.</p>
    </c:if>
</section>

<%@ include file="common/footer.jsp" %>
