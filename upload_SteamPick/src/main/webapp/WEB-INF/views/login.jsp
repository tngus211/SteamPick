<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="로그인" />
<%@ include file="common/header.jsp" %>

<%-- 회원가입 링크에도 돌아갈 주소를 넘겨서, 가입 → 로그인 → 원래 화면으로 이어지게 함 --%>
<c:url var="signupUrl" value="/member/signup">
  <c:if test="${not empty redirect}"><c:param name="redirect" value="${redirect}"/></c:if>
</c:url>

<div class="auth-box sp-panel">
  <h1 class="h4 mb-4 text-center">로그인</h1>

  <c:choose>
    <c:when test="${notMember}">
      <div class="alert alert-warning d-flex justify-content-between align-items-center gap-2" role="alert">
        <span><c:out value="${error}"/></span>
        <a href="${signupUrl}" class="btn btn-sm btn-sp text-nowrap">회원가입</a>
      </div>
    </c:when>
    <c:when test="${not empty error}">
      <div class="alert alert-danger" role="alert"><c:out value="${error}"/></div>
    </c:when>
    <c:when test="${not empty redirect}">
      <div class="alert alert-info" role="status">로그인 후 이용할 수 있습니다.</div>
    </c:when>
  </c:choose>

  <form method="post" action="${ctx}/member/login">
    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrf)}">
    <input type="hidden" name="redirect" value="${fn:escapeXml(redirect)}">
    <div class="mb-2">
      <label for="userId" class="visually-hidden">아이디</label>
      <input type="text" id="userId" name="userId" class="form-control" maxlength="20" required autofocus
             placeholder="아이디" autocomplete="username" value="${fn:escapeXml(userId)}">
    </div>
    <div class="mb-3">
      <label for="password" class="visually-hidden">비밀번호</label>
      <input type="password" id="password" name="password" class="form-control" maxlength="64" required
             placeholder="비밀번호" autocomplete="current-password">
    </div>
    <button type="submit" class="btn btn-sp w-100">로그인</button>
  </form>

  <p class="text-muted small text-center mt-4 mb-0">
    아직 회원이 아니신가요? <a href="${signupUrl}">회원가입</a>
  </p>
</div>

<%@ include file="common/footer.jsp" %>
