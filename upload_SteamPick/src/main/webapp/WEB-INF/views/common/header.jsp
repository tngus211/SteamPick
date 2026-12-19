<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="ctx" value="${pageContext.request.contextPath}" />
<c:set var="uri" value="${requestScope['jakarta.servlet.forward.servlet_path']}" />
<c:set var="csrf" value="${sessionScope.csrfToken}" />
<!DOCTYPE html>
<html lang="ko">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="csrf-token" content="${fn:escapeXml(csrf)}">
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
