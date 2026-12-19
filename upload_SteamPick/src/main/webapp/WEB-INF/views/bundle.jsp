<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="예산 묶음 추천" />
<%@ include file="common/header.jsp" %>

<section class="sp-panel mb-4">
  <h1 class="h4 mb-1">이 예산으로 살 수 있는 최고의 조합</h1>
  <p class="text-muted small mb-3">
    예산과 게임 수를 고르면, 그 안에서 <strong class="text-white">평점 합이 가장 높은 할인 게임 조합</strong>을 찾아 줍니다.
    스팀에서는 게임을 하나씩 비교해야 하지만, SteamPick은 가능한 조합을 모두 따져서 한 번에 골라 줍니다.
  </p>

  <form id="bundleForm" class="row g-2 align-items-end" novalidate>
    <div class="col-md-4">
      <label for="bundleBudget" class="form-label">예산 (원, 최대 500,000)</label>
      <input type="text" id="bundleBudget" class="form-control" inputmode="numeric" maxlength="7" placeholder="예: 20000" autocomplete="off">
    </div>
    <div class="col-md-3">
      <label for="bundleCount" class="form-label">최대 게임 수</label>
      <select id="bundleCount" class="form-select">
        <option value="2">2개</option>
        <option value="3" selected>3개</option>
        <option value="4">4개</option>
        <option value="5">5개</option>
      </select>
    </div>
    <div class="col-md-5 d-grid">
      <button type="submit" class="btn btn-sp">최고의 조합 찾기</button>
    </div>
  </form>
  <p class="text-muted small mt-3 mb-0">
    점수 = 메타크리틱 점수 (없으면 스팀 긍정 평가 비율, 70점 이상만) · 가격 = 1달러 <fmt:formatNumber value="${exchangeRate}" pattern="#,###"/>원 기준 환산가
  </p>
</section>

<div id="bundleStatus"></div>

<div id="bundleResult" class="d-none">
  <div class="sp-panel mb-3 d-md-flex justify-content-between align-items-center gap-3">
    <div id="bundleSummary" class="summary-box" aria-live="polite"></div>
    <div class="mt-2 mt-md-0 text-nowrap">
      <button type="button" id="favAllBtn" class="btn btn-outline-sp">♡ 조합 전체 찜하기</button>
    </div>
  </div>
  <p id="bundleCompare" class="small text-muted"></p>
  <div id="bundleGrid" class="row g-3"></div>
  <p id="favAllMsg" class="small mt-3" role="status"></p>
</div>

<script src="${ctx}/assets/js/bundle.js?v=${assetVersion}" defer></script>
<%@ include file="common/footer.jsp" %>
