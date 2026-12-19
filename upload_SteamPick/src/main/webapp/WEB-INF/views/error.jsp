<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="오류" />
<c:set var="code" value="${requestScope['jakarta.servlet.error.status_code']}" />
<%@ include file="common/header.jsp" %>

<div class="sp-panel text-center my-5 py-5">
  <c:choose>
    <c:when test="${code == 404}">
      <h1 class="h3">페이지를 찾을 수 없습니다</h1>
      <p class="text-muted">주소가 잘못되었거나 삭제된 페이지입니다.</p>
    </c:when>
    <c:otherwise>
      <h1 class="h3">일시적인 오류가 발생했습니다</h1>
      <p class="text-muted">잠시 후 다시 시도해 주세요.</p>
    </c:otherwise>
  </c:choose>
  <a class="btn btn-sp mt-2" href="${ctx}/main">메인으로</a>
</div>

<%@ include file="common/footer.jsp" %>
