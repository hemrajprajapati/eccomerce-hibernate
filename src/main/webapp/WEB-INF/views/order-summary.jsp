<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="pageTitle" value="Order Summary" scope="request"/>
<%@ include file="common/header.jsp" %>

<div class="container py-4">
    <nav aria-label="Checkout steps" class="mb-3">
        <ol class="breadcrumb mb-0">
            <li class="breadcrumb-item"><a href="${ctx}/cart">Cart</a></li>
            <li class="breadcrumb-item active" aria-current="page">Order Summary</li>
            <li class="breadcrumb-item text-muted">Payment / Confirmation</li>
        </ol>
    </nav>
    <h1 class="h3 mb-4">Order Summary</h1>

    <form action="${ctx}/checkout-summary" method="post" novalidate>
    <input type="hidden" name="_csrf" value="${csrfToken}">
    <c:if test="${not empty errors}">
        <div class="alert alert-danger" role="alert">
            <i class="bi bi-exclamation-triangle"></i> Please fix the highlighted fields below.
        </div>
    </c:if>
    <div class="row g-4">
        <div class="col-lg-8">
            <div class="card shadow-sm">
                <div class="card-header bg-white fw-semibold">Items in this order</div>
                <div class="table-responsive">
                    <table class="table mb-0 align-middle">
                        <thead class="table-light">
                        <tr><th>Product</th><th class="text-end">Unit price</th><th class="text-center">Qty</th><th class="text-end">Subtotal</th></tr>
                        </thead>
                        <tbody>
                        <c:forEach var="_cartLine" items="${summary.lines}">
                            <tr>
                                <td>
                                    <div class="d-flex align-items-center gap-2">
                                        <img src="<c:out value='${_cartLine.imageUrl}'/>" alt="" class="cart-thumb-sm rounded">
                                        <c:out value="${_cartLine.name}"/>
                                    </div>
                                </td>
                                <td class="text-end text-nowrap"><fmt:formatNumber value="${_cartLine.unitPrice}" type="currency" currencySymbol="₹"/></td>
                                <td class="text-center">${_cartLine.quantity}</td>
                                <td class="text-end text-nowrap"><fmt:formatNumber value="${_cartLine.lineTotal}" type="currency" currencySymbol="₹"/></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </div>
            <div class="card shadow-sm mt-3">
                <div class="card-header bg-white fw-semibold"><i class="bi bi-geo-alt"></i> Contact &amp; delivery address</div>
                <div class="card-body">
                    <p class="small text-muted mb-3">
                        Ordering as <strong><c:out value="${sessionScope.user.fullName}"/></strong>
                        (<c:out value="${sessionScope.user.email}"/>)
                    </p>
                    <div class="row g-3">
                        <div class="col-md-6">
                            <label for="shipName" class="form-label">Receiver's full name</label>
                            <input type="text" id="shipName" name="shipName" maxlength="100" required autocomplete="name"
                                   class="form-control ${not empty errors.shipName ? 'is-invalid' : ''}" value="<c:out value='${shipName}'/>">
                            <div class="invalid-feedback"><c:out value="${errors.shipName}"/></div>
                        </div>
                        <div class="col-md-6">
                            <label for="shipEmail" class="form-label">Email (for your receipt)</label>
                            <input type="email" id="shipEmail" name="shipEmail" maxlength="150" required autocomplete="email"
                                   class="form-control ${not empty errors.shipEmail ? 'is-invalid' : ''}" value="<c:out value='${shipEmail}'/>">
                            <div class="invalid-feedback"><c:out value="${errors.shipEmail}"/></div>
                        </div>
                        <div class="col-12">
                            <label for="shipPhone" class="form-label">Mobile number <span class="text-muted small">(verified by OTP)</span></label>
                            <%-- js/app.js drives the OTP: data-verified-phone is the number already verified on this account --%>
                            <div class="otp-box" id="otp-box"
                                 data-verified-phone="<c:out value='${verifiedPhone}'/>"
                                 data-send-url="${ctx}/otp/send" data-verify-url="${ctx}/otp/verify"
                                 data-csrf="${csrfToken}">
                                <div class="input-group has-validation">
                                    <span class="input-group-text">+91</span>
                                    <input type="tel" id="shipPhone" name="shipPhone" maxlength="15" required autocomplete="tel-national"
                                           inputmode="numeric" placeholder="10-digit mobile number"
                                           class="form-control ${not empty errors.shipPhone ? 'is-invalid' : ''}" value="<c:out value='${shipPhone}'/>">
                                    <span class="input-group-text text-success d-none" id="otp-verified-badge">
                                        <i class="bi bi-patch-check-fill"></i>&nbsp;Verified</span>
                                    <button type="button" class="btn btn-outline-primary" id="otp-send">Send OTP</button>
                                    <div class="invalid-feedback"><c:out value="${errors.shipPhone}"/></div>
                                </div>
                                <div class="input-group mt-2 otp-code-row d-none" id="otp-code-row">
                                    <input type="text" id="otp-code" class="form-control" maxlength="6" inputmode="numeric"
                                           autocomplete="one-time-code" placeholder="Enter 6-digit OTP" aria-label="OTP">
                                    <button type="button" class="btn btn-primary" id="otp-verify">Verify</button>
                                </div>
                                <div class="form-text" id="otp-status" role="status" aria-live="polite"></div>
                                <c:if test="${otpDevMode}">
                                    <div class="form-text text-warning-emphasis"><i class="bi bi-cone-striped"></i>
                                        Development mode: no SMS provider is configured, so the OTP is shown here and in the server log.</div>
                                </c:if>
                            </div>
                        </div>
                        <div class="col-12">
                            <label for="shipAddress" class="form-label">Address (house no., building, street, area)</label>
                            <textarea id="shipAddress" name="shipAddress" rows="2" maxlength="255" required autocomplete="street-address"
                                      class="form-control ${not empty errors.shipAddress ? 'is-invalid' : ''}"><c:out value="${shipAddress}"/></textarea>
                            <div class="invalid-feedback"><c:out value="${errors.shipAddress}"/></div>
                        </div>
                        <div class="col-sm-7">
                            <label for="shipCity" class="form-label">City</label>
                            <input type="text" id="shipCity" name="shipCity" maxlength="60" required autocomplete="address-level2"
                                   class="form-control ${not empty errors.shipCity ? 'is-invalid' : ''}" value="<c:out value='${shipCity}'/>">
                            <div class="invalid-feedback"><c:out value="${errors.shipCity}"/></div>
                        </div>
                        <div class="col-sm-5">
                            <label for="shipPincode" class="form-label">PIN code</label>
                            <input type="text" id="shipPincode" name="shipPincode" maxlength="6" required autocomplete="postal-code"
                                   inputmode="numeric" class="form-control ${not empty errors.shipPincode ? 'is-invalid' : ''}"
                                   value="<c:out value='${shipPincode}'/>">
                            <div class="invalid-feedback"><c:out value="${errors.shipPincode}"/></div>
                        </div>
                    </div>
                </div>
            </div>

            <div class="card shadow-sm mt-3">
                <div class="card-header bg-white fw-semibold"><i class="bi bi-wallet2"></i> Payment method</div>
                <div class="list-group list-group-flush payment-options">
                    <label class="list-group-item d-flex gap-3 py-3 ${summary.codAvailable ? '' : 'disabled'}">
                        <input class="form-check-input flex-shrink-0 mt-1" type="radio" name="paymentMethod" value="COD"
                            ${paymentMethod == 'COD' ? 'checked' : ''} ${summary.codAvailable ? '' : 'disabled'}>
                        <span>
                            <span class="fw-semibold"><i class="bi bi-cash-coin text-success"></i> Cash on Delivery</span>
                            <span class="d-block small text-muted">
                                <c:choose>
                                    <c:when test="${summary.codAvailable}">Pay in cash when your order arrives.</c:when>
                                    <c:otherwise>Not available for orders above
                                        <fmt:formatNumber value="${summary.codMaxAmount}" type="currency" currencySymbol="₹" maxFractionDigits="0"/>.</c:otherwise>
                                </c:choose>
                            </span>
                        </span>
                    </label>
                    <label class="list-group-item d-flex gap-3 py-3 ${onlineAvailable ? '' : 'disabled'}">
                        <input class="form-check-input flex-shrink-0 mt-1" type="radio" name="paymentMethod" value="ONLINE"
                            ${paymentMethod == 'ONLINE' ? 'checked' : ''} ${onlineAvailable ? '' : 'disabled'}>
                        <span>
                            <span class="fw-semibold"><i class="bi bi-credit-card text-primary"></i> Pay Online</span>
                            <span class="d-block small text-muted">
                                <c:choose>
                                    <c:when test="${onlineAvailable}">UPI, cards, netbanking or wallets, securely via Razorpay.</c:when>
                                    <c:otherwise>Not available right now.</c:otherwise>
                                </c:choose>
                            </span>
                        </span>
                    </label>
                </div>
                <c:if test="${not empty errors.paymentMethod}">
                    <div class="card-body pt-0"><div class="text-danger small"><c:out value="${errors.paymentMethod}"/></div></div>
                </c:if>
            </div>
            <a href="${ctx}/cart" class="btn btn-link mt-2 px-0"><i class="bi bi-arrow-left"></i> Back to cart</a>
        </div>

        <div class="col-lg-4">
            <div class="card shadow-sm summary-card">
                <div class="card-header bg-white fw-semibold">Payment details</div>
                <div class="card-body">
                    <%@ include file="common/price-breakdown.jsp" %>
                </div>
                <div class="card-footer bg-white">
                    <div class="payable-box mb-3">
                        <div class="small text-uppercase">Total Payable Amount</div>
                        <div class="payable-amount"><fmt:formatNumber value="${summary.total}" type="currency" currencySymbol="₹"/></div>
                    </div>
                    <button type="submit" class="btn btn-success w-100 btn-lg">
                        <i class="bi bi-bag-check"></i> Place Order
                    </button>
                    <p class="small text-muted text-center mt-2 mb-0">
                        Cash on Delivery: pay when it arrives. Online: you'll pay on the next step.
                    </p>
                </div>
            </div>
        </div>
    </div>
    </form>
</div>

<%@ include file="common/footer.jsp" %>
