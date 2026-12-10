<%@ include file="layout.jspf" %>
<section class="card result-card"><img src="${contextPath}/resources/art/profile.svg" alt="" width="280" height="210"><p class="eyebrow">ADMINISTRATION / SEARCH INDEX</p><h1>Elasticsearch result</h1><p class="notice" role="status"><c:out value="${result}"/></p><a class="button" href="${contextPath}/welcome">Return home <span aria-hidden="true">&#8599;</span></a></section>
<%@ include file="footer.jspf" %>
