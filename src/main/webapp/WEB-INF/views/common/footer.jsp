<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
</main>
<footer class="bg-dark text-light py-4 mt-5">
    <div class="container d-flex flex-column flex-md-row justify-content-between align-items-center gap-2 text-center">
        <span>&copy; 2026 ShopEase. All rights reserved.</span>
        <span>
            <a class="link-light me-3" href="${pageContext.request.contextPath}/">Home</a>
            <a class="link-light" href="${pageContext.request.contextPath}/about">About Us</a>
        </span>
    </div>
</footer>
<%-- Layout end: RequireJS (CDN) loads every stylesheet and script via js/main.js --%>
<c:url var="requireMain" value="/js/main.js"><c:param name="v" value="${initParam.assetVersion}"/></c:url>
<script src="https://cdn.jsdelivr.net/npm/requirejs@2.3.8/require.min.js"
        data-main="${requireMain}" data-asset-version="${initParam.assetVersion}"></script>
</body>
</html>
