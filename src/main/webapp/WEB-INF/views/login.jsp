<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Login" scope="request"/>
<%@ include file="common/header.jsp" %>

<div class="container py-5">
    <div class="card shadow-sm mx-auto auth-card">
        <div class="card-body p-4">
            <h2 class="h4 mb-4 text-center">Welcome back</h2>
            <c:if test="${not empty error}">
                <div class="alert alert-danger"><c:out value="${error}"/></div>
            </c:if>
            <form action="${ctx}/login" method="post">
                <input type="hidden" name="_csrf" value="${csrfToken}">
                <div class="mb-3">
                    <label for="email" class="form-label">Email</label>
                    <input type="email" class="form-control" id="email" name="email"
                           value="<c:out value='${email}'/>" required autofocus>
                </div>
                <div class="mb-2">
                    <label for="password" class="form-label">Password</label>
                    <input type="password" class="form-control" id="password" name="password" required>
                </div>
                <div class="mb-4 text-end">
                    <a href="${ctx}/forgot-password" class="small">Forgot password?</a>
                </div>
                <button type="submit" class="btn btn-primary w-100">Login</button>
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
            <p class="text-center mt-3 mb-0">New here? <a href="${ctx}/register">Create an account</a></p>
        </div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
