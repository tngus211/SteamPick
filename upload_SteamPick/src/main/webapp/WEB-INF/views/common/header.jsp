<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="ctx" value="${pageContext.request.contextPath}" />
<c:set var="uri" value="${requestScope['jakarta.servlet.forward.servlet_path']}" />
<c:set var="csrf" value="${sessionScope.csrfToken}" />
<!DOCTYPE html>
<html lang="ko" data-theme="light" data-bs-theme="light">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="csrf-token" content="${fn:escapeXml(csrf)}">
<%-- 첫 화면이 번쩍이지 않도록 CSS 로딩 전에 저장된 테마(없으면 OS 설정)를 먼저 적용 --%>
<script>
(function () {
  var t = 'light';
  try {
    t = localStorage.getItem('sp-theme');
    if (t !== 'light' && t !== 'dark') {
      t = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
    }
  } catch (e) { t = 'light'; }
  document.documentElement.setAttribute('data-theme', t);
  document.documentElement.setAttribute('data-bs-theme', t);
})();
</script>
<title>${fn:escapeXml(pageTitle)} | SteamPick</title>
<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
<link href="https://cdn.jsdelivr.net/gh/orioncactus/pretendard@v1.3.9/dist/web/static/pretendard.min.css" rel="stylesheet">
<link href="${ctx}/assets/css/steam-theme.css?v=${assetVersion}" rel="stylesheet">
<script src="${ctx}/assets/js/common.js?v=${assetVersion}" defer></script>
</head>
<body data-ctx="${fn:escapeXml(ctx)}" data-logged-in="${not empty sessionScope.loginMember}">
<nav class="navbar navbar-expand-lg sp-navbar">
  <div class="container">
    <a class="navbar-brand" href="${ctx}/main"><span class="brand-mark">SP</span>SteamPick</a>
    <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#mainNav"
            aria-controls="mainNav" aria-expanded="false" aria-label="메뉴 열기">
      <span class="navbar-toggler-icon"></span>
    </button>
    <div class="collapse navbar-collapse" id="mainNav">
      <ul class="navbar-nav me-auto">
        <li class="nav-item"><a class="nav-link ${uri == '/main' or uri == '/game' ? 'active' : ''}" href="${ctx}/main">추천</a></li>
        <li class="nav-item"><a class="nav-link ${uri == '/bundle' ? 'active' : ''}" href="${ctx}/bundle">예산 묶음 추천</a></li>
        <li class="nav-item"><a class="nav-link ${uri == '/favorites' ? 'active' : ''}" href="${ctx}/favorites">찜 목록</a></li>
        <li class="nav-item"><a class="nav-link ${uri == '/mypage' ? 'active' : ''}" href="${ctx}/mypage">마이페이지</a></li>
      </ul>
      <ul class="navbar-nav align-items-lg-center">
        <li class="nav-item ms-lg-2 me-2 my-2 my-lg-0">
          <button type="button" id="themeToggle" class="btn btn-outline-sp theme-toggle" aria-label="라이트/다크 모드 전환" title="라이트/다크 모드 전환">
            <svg class="icon-moon" viewBox="0 0 24 24" aria-hidden="true"><path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/></svg>
            <svg class="icon-sun" viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/></svg>
          </button>
        </li>
        <c:choose>
          <c:when test="${not empty sessionScope.loginMember}">
            <li class="nav-item"><span class="navbar-text me-3"><c:out value="${sessionScope.loginMember.name}"/>님</span></li>
            <li class="nav-item">
              <form method="post" action="${ctx}/member/logout" class="d-inline">
                <input type="hidden" name="_csrf" value="${fn:escapeXml(csrf)}">
                <button type="submit" class="btn btn-sm btn-outline-sp">로그아웃</button>
              </form>
            </li>
          </c:when>
          <c:otherwise>
            <li class="nav-item"><a class="nav-link" href="${ctx}/member/login">로그인</a></li>
            <li class="nav-item"><a class="btn btn-sm btn-sp ms-lg-2" href="${ctx}/member/signup">회원가입</a></li>
          </c:otherwise>
        </c:choose>
      </ul>
    </div>
  </div>
</nav>

<script>
document.getElementById('themeToggle').addEventListener('click', function () {
  var next = document.documentElement.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
  document.documentElement.setAttribute('data-theme', next);
  document.documentElement.setAttribute('data-bs-theme', next);
  try { localStorage.setItem('sp-theme', next); } catch (e) {}
});
</script>

<main class="container py-4">
<%-- 리다이렉트 후 1회성 알림 --%>
<c:if test="${not empty sessionScope.flashMsg}">
  <div class="alert alert-${fn:escapeXml(sessionScope.flashType)} alert-dismissible fade show" role="alert">
    <c:out value="${sessionScope.flashMsg}"/>
    <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="닫기"></button>
  </div>
  <c:remove var="flashMsg" scope="session"/>
  <c:remove var="flashType" scope="session"/>
</c:if>
