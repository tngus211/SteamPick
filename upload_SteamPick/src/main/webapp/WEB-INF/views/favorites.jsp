<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="찜 목록" />
<%@ include file="common/header.jsp" %>

<h1 class="h4 mb-3">내 찜 목록</h1>

<section class="sp-panel mb-4">
  <form id="budgetForm" class="row g-2 align-items-end" novalidate>
    <div class="col-md-4">
      <label for="favBudget" class="form-label">내 예산 (원)</label>
      <input type="text" id="favBudget" class="form-control" inputmode="numeric" maxlength="11" placeholder="예: 30000" autocomplete="off">
    </div>
    <div class="col-md-2 d-grid">
      <button type="submit" class="btn btn-sp">비교하기</button>
    </div>
    <div class="col-md-6">
      <div id="summary" class="summary-box" aria-live="polite"></div>
    </div>
  </form>
  <p class="text-muted small mt-3 mb-0">
    게임 가격은 스팀 한국 가격을 우선 사용하고, 없으면 CheapShark 달러 가격 × <fmt:formatNumber value="${exchangeRate}" pattern="#,###"/>원으로 계산합니다.
  </p>
</section>

<div id="favStatus"></div>
<div id="favGrid" class="row g-3"></div>

<script src="${ctx}/assets/js/favorites.js?v=${assetVersion}" defer></script>
<%@ include file="common/footer.jsp" %>
