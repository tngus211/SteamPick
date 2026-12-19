<%@ page pageEncoding="UTF-8" %>
</main>

<footer class="sp-footer">
  <div class="container d-md-flex justify-content-between">
    <div>
      <strong>SteamPick</strong> · 예산 기반 스팀 할인 게임 추천<br>
      가격 정보 제공: <a href="https://www.cheapshark.com" target="_blank" rel="noopener noreferrer">CheapShark</a>
      · 게임 상세 정보: <a href="https://store.steampowered.com" target="_blank" rel="noopener noreferrer">Steam Store</a>
    </div>
    <div class="mt-2 mt-md-0 text-md-end">
      환산가는 1달러 = <fmt:formatNumber value="${exchangeRate}" pattern="#,###"/>원 기준이며 스팀 한국 가격과 다를 수 있습니다.<br>
      본 사이트는 Valve Corporation과 관련이 없는 학습용 프로젝트입니다.
    </div>
  </div>
</footer>
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
