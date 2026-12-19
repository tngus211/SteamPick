/* 예산 묶음 추천: /api/games/bundle 호출 → 조합 카드 + 요약 + 조합 전체 찜하기 */
(function () {
  'use strict';

  var form = document.getElementById('bundleForm');
  var budgetInput = document.getElementById('bundleBudget');
  var countSelect = document.getElementById('bundleCount');
  var statusBox = document.getElementById('bundleStatus');
  var result = document.getElementById('bundleResult');
  var summary = document.getElementById('bundleSummary');
  var compare = document.getElementById('bundleCompare');
  var grid = document.getElementById('bundleGrid');
  var favAllBtn = document.getElementById('favAllBtn');
  var favAllMsg = document.getElementById('favAllMsg');
  var current = [];

  var saved = SP.digits(SP.savedBudget());
  if (saved && Number(saved) <= 500000) budgetInput.value = SP.num(saved);

  budgetInput.addEventListener('input', function () {
    var d = SP.digits(budgetInput.value).slice(0, 6);
    budgetInput.value = d ? SP.num(d) : '';
  });

  form.addEventListener('submit', function (e) {
    e.preventDefault();
    var budget = SP.digits(budgetInput.value);
    if (!budget) {
      SP.status(statusBox, 'error', '예산을 입력하세요.');
      budgetInput.focus();
      return;
    }
    SP.savedBudget(budget);
    load(budget, countSelect.value);
  });

  function load(budget, count) {
    result.classList.add('d-none');
    favAllMsg.textContent = '';
    SP.status(statusBox, 'loading', '가능한 조합을 계산하는 중...');
    SP.api('/api/games/bundle?budget=' + budget + '&count=' + count).then(function (res) {
      if (!res.ok) {
        SP.status(statusBox, 'error', res.message);
        return;
      }
      var d = res.data;
      current = d.items;
      if (!d.items.length) {
        SP.status(statusBox, 'empty', '이 예산으로 살 수 있는 평점 70점 이상 할인 게임이 없습니다. 예산을 늘려 보세요.');
        return;
      }
      SP.status(statusBox, null);
      render(d);
      result.classList.remove('d-none');
    });
  }

  function render(d) {
    SP.clear(summary);
    summary.appendChild(document.createTextNode(d.items.length + '개 게임 · 총 '));
    summary.appendChild(SP.el('strong', { className: 'text-white', text: '약 ' + SP.krw(d.totalKrw) }));
    summary.appendChild(document.createTextNode(' / 예산 ' + SP.krw(d.budgetKrw) + ' → '));
    summary.appendChild(SP.el('span', { className: 'under', text: SP.krw(d.remainingKrw) + ' 남음' }));
    summary.appendChild(SP.el('div', { className: 'small text-muted', text: '평균 점수 ' + d.avgScore + '점 · 후보 ' + d.candidateCount + '개 중에서 계산' }));

    // 단순히 점수 높은 순으로 담는 방법(그리디)과 비교
    if (d.greedyAvgScore !== null && Number(d.greedyAvgScore) * d.greedyCount < Number(d.avgScore) * d.items.length) {
      compare.textContent = '참고: 점수 높은 게임부터 차례로 담으면 ' + d.greedyCount + '개 · 평균 ' + d.greedyAvgScore +
        '점이지만, 모든 조합을 따져 보면 더 좋은 조합(' + d.items.length + '개 · 평균 ' + d.avgScore + '점)을 찾을 수 있습니다.';
    } else {
      compare.textContent = '';
    }

    SP.clear(grid);
    d.items.forEach(function (g) { grid.appendChild(card(g)); });
    favAllBtn.disabled = false;
  }

  function card(g) {
    var col = SP.el('div', { className: 'col-12 col-md-6 col-lg-4' });
    var a = SP.el('a', { className: 'game-card', href: SP.ctx + '/game?appId=' + encodeURIComponent(g.steamAppId), title: g.title });
    a.appendChild(SP.img(g.thumbUrl, g.title + ' 썸네일', 'thumb'));
    var body = SP.el('div', { className: 'body' });
    body.appendChild(SP.el('div', { className: 'title', text: g.title }));

    var meta = SP.el('div', { className: 'meta d-flex align-items-center gap-1 mb-2' });
    meta.appendChild(SP.el('span', { className: 'score-badge', title: '추천 점수', text: g.qualityScore + '점' }));
    meta.appendChild(SP.el('span', {
      className: 'text-truncate',
      text: (g.metacriticScore ? '메타크리틱' : '스팀 긍정 ' + (g.steamRatingCount ? SP.num(g.steamRatingCount) + '명' : '')) + ' · $' + Number(g.salePriceUsd).toFixed(2)
    }));
    body.appendChild(meta);

    var discount = g.savingsPercent ? Math.round(Number(g.savingsPercent)) : 0;
    body.appendChild(SP.priceLine(discount,
      g.estimatedNormalPriceKrw !== null ? SP.krw(g.estimatedNormalPriceKrw) : null,
      '약 ' + SP.krw(g.estimatedPriceKrw)));
    a.appendChild(body);
    col.appendChild(a);
    return col;
  }

  // 조합 전체 찜하기 → 찜 목록에서 총액 vs 예산 비교로 이어짐
  favAllBtn.addEventListener('click', function () {
    if (!SP.loggedIn) {
      location.href = SP.ctx + '/member/login?redirect=' + encodeURIComponent(SP.ctx + '/bundle');
      return;
    }
    favAllBtn.disabled = true;
    var done = 0;
    var failed = 0;
    favAllMsg.className = 'small mt-3 text-muted';
    favAllMsg.textContent = '찜하는 중... (0/' + current.length + ')';

    // 한 개씩 순서대로 요청 (외부 API 에 요청이 한꺼번에 몰리지 않도록)
    current.reduce(function (chain, g) {
      return chain.then(function () {
        return SP.api('/api/favorites', { method: 'POST', body: { appId: g.steamAppId } }).then(function (res) {
          if (res.ok || res.status === 409) done++; else failed++;
          favAllMsg.textContent = '찜하는 중... (' + (done + failed) + '/' + current.length + ')';
        });
      });
    }, Promise.resolve()).then(function () {
      SP.clear(favAllMsg);
      favAllMsg.className = 'small mt-3 ' + (failed ? 'text-warning' : 'text-success');
      favAllMsg.appendChild(document.createTextNode(done + '개를 찜 목록에 담았습니다' + (failed ? ' (' + failed + '개 실패)' : '') + '. '));
      favAllMsg.appendChild(SP.el('a', { href: SP.ctx + '/favorites', text: '찜 목록에서 총액 확인하기 →' }));
    });
  });

  // 메인에서 쓰던 예산이 있으면 바로 계산
  if (budgetInput.value) load(SP.digits(budgetInput.value), countSelect.value);
})();
