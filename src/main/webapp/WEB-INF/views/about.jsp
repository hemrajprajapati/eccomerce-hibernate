<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="About Us" scope="request"/>
<%@ include file="common/header.jsp" %>

<section class="hero py-5">
    <div class="container text-center py-3">
        <h1 class="fw-bold">About ShopEase</h1>
        <p class="lead mb-0">Making online shopping simple, affordable and enjoyable since 2026.</p>
    </div>
</section>

<div class="container py-5">
    <div class="row g-4 mb-5">
        <div class="col-lg-6">
            <h2 class="h3">Our Story</h2>
            <p>ShopEase started with a simple idea: everyone deserves access to quality products without the hassle.
                What began as a small catalogue has grown into a store serving customers who value
                great prices, honest descriptions and reliable delivery.</p>
        </div>
        <div class="col-lg-6">
            <h2 class="h3">Our Mission</h2>
            <p>We carefully select every product we sell, work directly with trusted suppliers,
                and put customer satisfaction at the heart of everything we do.</p>
        </div>
    </div>

    <div class="row row-cols-1 row-cols-md-3 g-4 text-center">
        <div class="col">
            <div class="card h-100 border-0 shadow-sm p-4">
                <i class="bi bi-truck fs-1 text-primary"></i>
                <h3 class="h5 mt-3">Fast Delivery</h3>
                <p class="text-muted mb-0">Orders are dispatched within 24 hours.</p>
            </div>
        </div>
        <div class="col">
            <div class="card h-100 border-0 shadow-sm p-4">
                <i class="bi bi-shield-check fs-1 text-primary"></i>
                <h3 class="h5 mt-3">Secure Shopping</h3>
                <p class="text-muted mb-0">Your data and passwords are always protected.</p>
            </div>
        </div>
        <div class="col">
            <div class="card h-100 border-0 shadow-sm p-4">
                <i class="bi bi-arrow-repeat fs-1 text-primary"></i>
                <h3 class="h5 mt-3">Easy Returns</h3>
                <p class="text-muted mb-0">Not happy? Return it within 30 days.</p>
            </div>
        </div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
