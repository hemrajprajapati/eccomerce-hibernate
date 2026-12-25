<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Forgot Password" scope="request"/>
<%@ include file="common/header.jsp" %>

<div class="container py-5">
    <div class="card shadow-sm mx-auto auth-card">
        <div class="card-body p-4">
            <h2 class="h4 mb-2 text-center">Reset your password</h2>
            <c:if test="${not empty error}">
                <div class="alert alert-danger"><c:out value="${error}"/></div>
            </c:if>

            <c:choose>
                <c:when test="${verified}">
                    <p class="text-muted text-center">Choose a new password for
                        <strong><c:out value="${email}"/></strong>.</p>
                    <form action="${ctx}/forgot-password" method="post">
                        <input type="hidden" name="_csrf" value="${csrfToken}">
                        <input type="hidden" name="step" value="reset">
                        <div class="mb-3">
                            <label for="password" class="form-label">New Password</label>
                            <input type="password" class="form-control" id="password" name="password"
                                   minlength="6" required autofocus>
                        </div>
                        <div class="mb-4">
                            <label for="confirmPassword" class="form-label">Confirm New Password</label>
                            <input type="password" class="form-control" id="confirmPassword" name="confirmPassword" required>
                        </div>
                        <button type="submit" class="btn btn-primary w-100">Reset Password</button>
                    </form>
                </c:when>
                <c:otherwise>
                    <p class="text-muted text-center">Enter the email address you registered with.</p>
                    <form action="${ctx}/forgot-password" method="post">
                        <input type="hidden" name="_csrf" value="${csrfToken}">
                        <input type="hidden" name="step" value="verify">
                        <div class="mb-4">
                            <label for="email" class="form-label">Email</label>
                            <input type="email" class="form-control" id="email" name="email"
                                   value="<c:out value='${email}'/>" required autofocus>
                        </div>
                        <button type="submit" class="btn btn-primary w-100">Verify Email</button>
                    </form>
                </c:otherwise>
            </c:choose>
            <p class="text-center mt-3 mb-0"><a href="${ctx}/login">Back to login</a></p>
        </div>
    </div>
</div>

<%@ include file="common/footer.jsp" %>
