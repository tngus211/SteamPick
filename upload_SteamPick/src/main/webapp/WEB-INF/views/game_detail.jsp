<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="게임 상세" />
<%@ include file="common/header.jsp" %>

<div id="detailRoot" data-app-id="${appId}">
  <p class="mb-3"><a href="${ctx}/main" id="backLink">&larr; 목록으로</a></p>

  <div id="detailStatus"></div>

  <div id="detail" class="d-none">
    <div id="notice" class="alert alert-warning d-none" role="status"></div>

    <div class="row g-4">
      <div class="col-lg-7">
        <img id="heroImg" class="detail-hero" alt="">
      </div>
      <div class="col-lg-5">
        <h1 id="gameTitle" class="h3 mb-2"></h1>
        <div id="genres" class="mb-3"></div>

        <div class="price-box mb-3">
          <div class="label">스팀 한국 가격</div>
          <div id="krwPrice"></div>
          <div id="usdPrice" class="small text-muted mt-2"></div>
        </div>

        <%-- 역대 최저가와 비교한 "지금 사도 될까?" 판단 --%>
        <div id="verdictBox" class="verdict-box mb-3 d-none" role="status">
          <div class="d-flex align-items-center gap-2 mb-1">
            <span id="verdictBadge" class="verdict-badge"></span>
            <span class="small text-muted">지금 사도 될까?</span>
          </div>
          <div id="verdictText"></div>
          <div id="lowestText" class="small text-muted mt-1"></div>
        </div>

        <div class="d-flex flex-wrap gap-2 mb-3">
          <a id="buyBtn" class="btn btn-buy d-none" target="_blank" rel="noopener noreferrer">CheapShark에서 구매</a>
          <a id="steamBtn" class="btn btn-outline-sp" target="_blank" rel="noopener noreferrer">스팀 상점 페이지</a>
          <button id="favBtn" type="button" class="btn btn-outline-sp" aria-pressed="false">♡ 찜하기</button>
        </div>

        <div class="sp-panel py-2 px-3">
          <span class="text-muted small me-2">SteamPick 평균 평점</span>
          <span id="avgRating"></span>
        </div>
        <p class="small text-muted mt-2 mb-0">가격 정보 제공: CheapShark · 상세 정보: Steam Store</p>
      </div>
    </div>

    <h2 class="sp-section-title">게임 소개</h2>
    <p id="description" class="description"></p>

    <div id="shotSection">
      <h2 class="sp-section-title">스크린샷</h2>
      <div id="shots" class="row g-2"></div>
    </div>

    <h2 class="sp-section-title" id="reviews">리뷰 <span id="reviewCount" class="text-muted small"></span></h2>

    <%-- 리뷰 작성 폼: 로그인했고 아직 리뷰를 안 쓴 경우에만 JS 가 보여 줌 --%>
    <c:choose>
      <c:when test="${not empty sessionScope.loginMember}">
        <form id="reviewForm" class="sp-panel mb-4 d-none" novalidate>
          <div class="row g-2">
            <div class="col-md-3">
              <label for="reviewRating" class="form-label">평점</label>
              <select id="reviewRating" class="form-select" required>
                <option value="5">★★★★★ 5점</option>
                <option value="4">★★★★ 4점</option>
                <option value="3">★★★ 3점</option>
                <option value="2">★★ 2점</option>
                <option value="1">★ 1점</option>
              </select>
            </div>
            <div class="col-md-9">
              <label for="reviewContent" class="form-label">리뷰 내용 <span id="reviewLen" class="text-muted">(0/1000)</span></label>
              <textarea id="reviewContent" class="form-control" rows="3" maxlength="1000" required placeholder="이 게임에 대한 생각을 남겨 주세요."></textarea>
            </div>
          </div>
          <div class="d-flex justify-content-between align-items-center mt-2">
            <span id="reviewFormMsg" class="small" role="status"></span>
            <button type="submit" class="btn btn-sp">리뷰 등록</button>
          </div>
        </form>
        <p id="reviewDone" class="text-muted small d-none">이미 이 게임에 리뷰를 작성했습니다. 아래 목록에서 수정·삭제할 수 있습니다.</p>
      </c:when>
      <c:otherwise>
        <c:url var="loginUrl" value="/member/login">
          <c:param name="redirect" value="${ctx}/game?appId=${appId}" />
        </c:url>
        <p class="sp-panel text-muted small">
          리뷰를 작성하려면 <a href="${fn:escapeXml(loginUrl)}">로그인</a>해 주세요.
        </p>
      </c:otherwise>
    </c:choose>

    <div id="reviewStatus"></div>
    <ul id="reviewList" class="review-list"></ul>
    <nav id="reviewPager" aria-label="리뷰 페이지"></nav>
  </div>
</div>

<script src="${ctx}/assets/js/detail.js?v=${assetVersion}" defer></script>
<%@ include file="common/footer.jsp" %>
