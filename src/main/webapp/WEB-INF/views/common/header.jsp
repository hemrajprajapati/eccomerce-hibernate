<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<fmt:setLocale value="en_US" scope="request"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
    <meta name="theme-color" content="#212529">
    <title><c:out value="${empty pageTitle ? 'ShopEase' : pageTitle.concat(' | ShopEase')}"/></title>
    <%-- Bootstrap, Bootstrap Icons and css/style.css are loaded by RequireJS (js/main.js),
         started from the end of common/footer.jsp. preload.css only hides the page until they arrive. --%>
    <link href="<c:url value='/css/preload.css'/>" rel="stylesheet">
    <noscript><link href="<c:url value='/css/noscript.css'/>" rel="stylesheet"></noscript>
</head>
<body>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<nav class="navbar navbar-expand-lg navbar-dark bg-dark sticky-top">
    <div class="container">
        <a class="navbar-brand fw-bold" href="${ctx}/"><i class="bi bi-bag-heart-fill text-primary"></i> ShopEase</a>
        <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#mainNav"
                aria-controls="mainNav" aria-expanded="false" aria-label="Toggle navigation">
            <span class="navbar-toggler-icon"></span>
        </button>
        <div class="collapse navbar-collapse" id="mainNav">
            <ul class="navbar-nav me-auto">
                <li class="nav-item"><a class="nav-link" href="${ctx}/">Home</a></li>
                <li class="nav-item"><a class="nav-link" href="${ctx}/about">About Us</a></li>
                <c:if test="${not empty sessionScope.user}">
                    <li class="nav-item"><a class="nav-link" href="${ctx}/my-orders"><i class="bi bi-bag"></i> My Orders</a></li>
                </c:if>
                <c:if test="${sessionScope.user.backOffice}">
                    <li class="nav-item">
                        <a class="nav-link text-warning" href="${ctx}/admin"><i class="bi bi-speedometer2"></i>
                            ${sessionScope.user.admin ? 'Admin Dashboard' : 'Staff Portal'}</a>
                    </li>
                </c:if>
            </ul>
            <ul class="navbar-nav align-items-lg-center">
                <li class="nav-item me-lg-3">
                    <a class="nav-link cart-link" href="${ctx}/cart" aria-label="Cart, ${empty cartCount ? 0 : cartCount} item(s)">
                        <i class="bi bi-cart3"></i>
                        <span class="d-lg-none">Cart</span>
                        <span class="badge rounded-pill text-bg-warning cart-badge">${empty cartCount ? 0 : cartCount}</span>
                    </a>
                </li>
                <c:choose>
                    <c:when test="${not empty sessionScope.user}">
                        <li class="nav-item">
                            <span class="navbar-text d-block me-lg-3 py-2 py-lg-0">
                                <i class="bi bi-person-circle"></i> Hello, <c:out value="${sessionScope.user.fullName}"/>
                                <span class="badge user-type-badge user-type-${sessionScope.user.userType} ms-1"><c:out value="${sessionScope.user.userType.label}"/></span>
                            </span>
                        </li>
                        <li class="nav-item">
                            <form action="${ctx}/logout" method="post" class="d-inline pb-2 pb-lg-0">
                                <input type="hidden" name="_csrf" value="${csrfToken}">
                                <button type="submit" class="btn btn-outline-light btn-sm">
                                    <i class="bi bi-box-arrow-right"></i> Logout
                                </button>
                            </form>
                        </li>
                    </c:when>
                    <c:otherwise>
                        <li class="nav-item"><a class="nav-link" href="${ctx}/login"><i class="bi bi-box-arrow-in-right"></i> Login</a></li>
                        <li class="nav-item"><a class="btn btn-primary btn-sm ms-lg-2 my-2 my-lg-0" href="${ctx}/register"><i class="bi bi-person-plus"></i> Register</a></li>
                    </c:otherwise>
                </c:choose>
            </ul>
        </div>
    </div>
</nav>
<main>
<c:if test="${not empty sessionScope.flash}">
    <div class="container mt-3">
        <div class="alert alert-success alert-dismissible fade show" role="alert">
            <c:out value="${sessionScope.flash}"/>
            <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
        </div>
    </div>
    <c:remove var="flash" scope="session"/>
</c:if>
<c:if test="${not empty sessionScope.flashError}">
    <div class="container mt-3">
        <div class="alert alert-danger alert-dismissible fade show" role="alert">
            <i class="bi bi-exclamation-triangle-fill"></i> <c:out value="${sessionScope.flashError}"/>
            <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
        </div>
    </div>
    <c:remove var="flashError" scope="session"/>
</c:if>
