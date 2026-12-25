<%-- Direct requests for /index.jsp go to the home servlet, which loads products. --%>
<% response.sendRedirect(request.getContextPath() + "/"); %>
