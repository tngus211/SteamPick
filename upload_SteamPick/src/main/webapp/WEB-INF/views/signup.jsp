<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="회원가입" />
<%@ include file="common/header.jsp" %>

<c:url var="loginUrl" value="/member/login">
  <c:if test="${not empty redirect}"><c:param name="redirect" value="${redirect}"/></c:if>
</c:url>

<div class="auth-box sp-panel">
  <h1 class="h4 mb-4 text-center">회원가입</h1>

  <c:if test="${not empty error}">
    <div class="alert alert-danger" role="alert"><c:out value="${error}"/></div>
  </c:if>

  <form method="post" action="${ctx}/member/signup">
    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrf)}">
    <input type="hidden" name="redirect" value="${fn:escapeXml(redirect)}">
    <div class="mb-3">
      <label for="userId" class="form-label">아이디</label>
      <input type="text" id="userId" name="userId" class="form-control" required minlength="4" maxlength="20"
             pattern="[A-Za-z0-9_]{4,20}" autocomplete="username" aria-describedby="userIdHelp"
             title="4~20자의 영문, 숫자, 밑줄(_)" value="${fn:escapeXml(userId)}">
      <div id="userIdHelp" class="form-text">4~20자의 영문, 숫자, 밑줄(_)을 사용할 수 있습니다. (대소문자 구분 없음)</div>
    </div>
    <div class="mb-3">
      <label for="password" class="form-label">비밀번호</label>
      <input type="password" id="password" name="password" class="form-control" required minlength="4" maxlength="64"
             autocomplete="new-password" aria-describedby="passwordHelp" title="4자 이상">
      <div id="passwordHelp" class="form-text">4자 이상 입력해 주세요.</div>
    </div>
    <div class="mb-3">
      <label for="password2" class="form-label">비밀번호 확인</label>
      <input type="password" id="password2" name="password2" class="form-control" required minlength="4" maxlength="64" autocomplete="new-password">
    </div>
    <div class="mb-3">
      <label for="name" class="form-label">이름</label>
      <input type="text" id="name" name="name" class="form-control" required maxlength="50" autocomplete="name" value="${fn:escapeXml(name)}">
    </div>
    <div class="mb-4">
      <label for="email" class="form-label">이메일</label>
      <input type="email" id="email" name="email" class="form-control" required maxlength="100" autocomplete="email"
             placeholder="example@email.com" value="${fn:escapeXml(email)}">
    </div>
    <button type="submit" class="btn btn-sp w-100">가입하기</button>
  </form>

  <p class="text-muted small text-center mt-4 mb-0">이미 회원이신가요? <a href="${loginUrl}">로그인</a></p>
</div>

<%@ include file="common/footer.jsp" %>
