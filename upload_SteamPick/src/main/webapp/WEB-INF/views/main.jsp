<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="예산으로 게임 추천" />
<%@ include file="common/header.jsp" %>

<section class="sp-panel mb-4">
  <h1 class="h4 mb-1">예산 안에서 살 수 있는 스팀 할인 게임</h1>
  <p class="text-muted small mb-3">예산(원)을 입력하면 그 금액 이하로 살 수 있는 스팀 할인 게임을 추천합니다. 제목으로 검색할 수도 있습니다.</p>

  <form id="searchForm" class="row g-2 align-items-end" novalidate>
    <div class="col-md-3">
      <label for="budget" class="form-label">예산 (원)</label>
      <input type="text" id="budget" class="form-control" inputmode="numeric" maxlength="11" placeholder="예: 20000" autocomplete="off">
    </div>
    <div class="col-md-3">
      <label for="genre" class="form-label">장르</label>
      <select id="genre" class="form-select">
        <option value="">전체</option>
        <option value="액션">액션</option>
        <option value="어드벤처">어드벤처</option>
        <option value="RPG">RPG</option>
        <option value="전략">전략</option>
        <option value="시뮬레이션">시뮬레이션</option>
        <option value="인디">인디</option>
        <option value="캐주얼">캐주얼</option>
        <option value="레이싱">레이싱</option>
        <option value="스포츠">스포츠</option>
      </select>
    </div>
    <div class="col-md-3">
      <label for="sort" class="form-label">정렬</label>
      <select id="sort" class="form-select">
        <option value="savings">할인율 높은 순</option>
        <option value="price">가격 낮은 순</option>
        <option value="metacritic">메타크리틱 높은 순</option>
        <option value="rating">추천순 (Deal Rating)</option>
      </select>
    </div>
    <div class="col-md-6">
      <label for="q" class="form-label">제목 검색 (영문)</label>
      <input type="search" id="q" class="form-control" maxlength="100" placeholder="예: portal" autocomplete="off">
    </div>
    <div class="col-md-3 d-grid">
      <button type="submit" class="btn btn-sp">검색</button>
    </div>
  </form>

  <div class="d-flex flex-wrap align-items-center gap-2 mt-3 budget-chips">
    <span class="text-muted small">빠른 예산:</span>
    <button type="button" class="btn btn-outline-sp" data-budget="5000">5천원</button>
    <button type="button" class="btn btn-outline-sp" data-budget="10000">1만원</button>
    <button type="button" class="btn btn-outline-sp" data-budget="20000">2만원</button>
    <button type="button" class="btn btn-outline-sp" data-budget="30000">3만원</button>
    <button type="button" class="btn btn-outline-sp" data-budget="">제한 없음</button>
  </div>
  <p class="text-muted small mt-3 mb-0">
    1달러 = <fmt:formatNumber value="${exchangeRate}" pattern="#,###"/>원 기준 환산가 · 스팀 한국 가격과 다를 수 있음 (정확한 원화 가격은 상세 페이지에서 확인)
  </p>
</section>

<div class="d-flex justify-content-between align-items-center mb-2">
  <div id="resultInfo" class="text-muted small" aria-live="polite"></div>
</div>
<div id="listStatus"></div>
<div id="gameGrid" class="row g-3"></div>
<nav id="pager" class="mt-4" aria-label="게임 목록 페이지"></nav>

<script src="${ctx}/assets/js/main.js?v=${assetVersion}" defer></script>
<%@ include file="common/footer.jsp" %>
