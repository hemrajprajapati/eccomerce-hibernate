<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Register" scope="request"/>
<%@ include file="common/header.jsp" %>

<div class="container py-5">
    <div class="card shadow-sm mx-auto auth-card">
        <div class="card-body p-4">
            <h2 class="h4 mb-4 text-center">Create your account</h2>
            <c:if test="${not empty error}">
                <div class="alert alert-danger"><c:out value="${error}"/></div>
            </c:if>
            <form action="${ctx}/register" method="post" novalidate>
                <input type="hidden" name="_csrf" value="${csrfToken}">
                <div class="mb-3">
                    <label for="fullName" class="form-label">Full Name</label>
                    <input type="text" class="form-control" id="fullName" name="fullName" maxlength="100"
                           value="<c:out value='${fullName}'/>" required autofocus>
                </div>
                <div class="mb-3">
                    <label for="email" class="form-label">Email</label>
                    <input type="email" class="form-control" id="email" name="email" maxlength="150"
                           value="<c:out value='${email}'/>" required>
                </div>
                <div class="mb-3">
                    <label for="password" class="form-label">Password</label>
                    <input type="password" class="form-control" id="password" name="password" minlength="6" required>
                    <div class="form-text">At least 6 characters.</div>
                </div>
                <div class="mb-4">
                    <label for="confirmPassword" class="form-label">Confirm Password</label>
                    <input type="password" class="form-control" id="confirmPassword" name="confirmPassword" required>
                </div>
                <button type="submit" class="btn btn-primary w-100">Register</button>
            </form>
            <div class="divider-text my-3"><span>or</span></div>
            <div class="d-grid gap-2">
                <a href="${ctx}/google-login" class="btn btn-google">
                    <i class="bi bi-google"></i> Continue with Google
                </a>
                <a href="${ctx}/facebook-login" class="btn btn-facebook">
                    <i class="bi bi-facebook"></i> Continue with Facebook
                </a>
            </div>
            <p class="text-center mt-3 mb-0">Already have an account? <a href="${ctx}/login">Log in</a></p>
        </div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
