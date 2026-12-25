<%@ page contentType="text/html;charset=UTF-8" isErrorPage="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Error" scope="request"/>
<%@ include file="common/header.jsp" %>
<div class="container py-5 text-center">
    <h1 class="display-4"><c:out value="${requestScope['jakarta.servlet.error.status_code']}"/></h1>
    <p class="lead">Sorry, something went wrong or the page was not found.</p>
    <a href="${ctx}/" class="btn btn-primary">Back to Home</a>
</div>
<%@ include file="common/footer.jsp" %>
