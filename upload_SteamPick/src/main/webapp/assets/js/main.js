/* 메인: 예산·정렬·검색 → /api/games 호출 → 게임 카드 목록 + 페이지 이동 */
(function () {
  'use strict';

  var form = document.getElementById('searchForm');
  var budgetInput = document.getElementById('budget');
  var sortSelect = document.getElementById('sort');
  var qInput = document.getElementById('q');
  var genreSelect = document.getElementById('genre');
  var grid = document.getElementById('gameGrid');
  var statusBox = document.getElementById('listStatus');
  var pager = document.getElementById('pager');
  var info = document.getElementById('resultInfo');

  // 주소창의 조건으로 시작 (뒤로 가기 해도 같은 목록이 보이도록)
  var params = new URLSearchParams(location.search);
  var state = {
    budget: SP.digits(params.has('budget') ? params.get('budget') : SP.savedBudget()),
    sort: params.get('sort') || 'savings',
    q: params.get('q') || '',
    genre: params.get('genre') || '',
    page: Math.min(9, Math.max(0, parseInt(params.get('page') || '0', 10) || 0))   // 목록은 10페이지(0~9)까지
  };
  budgetInput.value = state.budget ? SP.num(state.budget) : '';
  sortSelect.value = state.sort;
  if (!sortSelect.value) { sortSelect.value = 'savings'; state.sort = 'savings'; }
  qInput.value = state.q;
  genreSelect.value = state.genre;
  if (!genreSelect.value) state.genre = '';

  // 예산 입력 시 천 단위 콤마
  budgetInput.addEventListener('input', function () {
    var d = SP.digits(budgetInput.value).slice(0, 9);
    budgetInput.value = d ? SP.num(d) : '';
  });

  form.addEventListener('submit', function (e) {
    e.preventDefault();
    readForm();
    state.page = 0;   // 조건을 바꾸면 첫 페이지로
    load();
  });
  sortSelect.addEventListener('change', function () {
    readForm();
    state.page = 0;
    load();
  });
  genreSelect.addEventListener('change', function () {
    readForm();
    state.page = 0;
    load();
  });
  document.querySelectorAll('[data-budget]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      var b = btn.getAttribute('data-budget');
      budgetInput.value = b ? SP.num(b) : '';
      readForm();
      state.page = 0;
      load();
    });
  });

  function readForm() {
    state.budget = SP.digits(budgetInput.value);
    state.sort = sortSelect.value;
    state.q = qInput.value.trim();
    state.genre = genreSelect.value;
    SP.savedBudget(state.budget);
  }

  function query() {
    var p = new URLSearchParams();
    if (state.budget) p.set('budget', state.budget);
    p.set('sort', state.sort);
    if (state.q) p.set('q', state.q);
    if (state.genre) p.set('genre', state.genre);
    p.set('page', String(state.page));
    return p.toString();
  }

  function load() {
    history.replaceState(null, '', location.pathname + '?' + query());
    SP.clear(grid);
    SP.clear(pager);
    info.textContent = '';
    SP.status(statusBox, 'loading', '게임 목록을 불러오는 중...');

    SP.api('/api/games?' + query()).then(function (res) {
      if (!res.ok) {
        SP.status(statusBox, 'error', res.message);
        return;
      }
      var d = res.data;
      if (!d.items.length) {
        SP.status(statusBox, 'empty', state.genre
          ? '이 조건에서 "' + state.genre + '" 장르 게임을 찾지 못했습니다. 처음 조회하는 게임은 장르를 확인하는 중이라 다시 검색하면 더 나올 수 있어요. 예산을 늘리거나 다른 페이지도 확인해 보세요.'
          : state.q
          ? '"' + state.q + '" 검색 결과가 없습니다. 다른 제목(영문)으로 검색해 보세요.'
          : '조건에 맞는 할인 게임이 없습니다. 예산을 늘려 보세요.');
        return;
      }
      SP.status(statusBox, null);

      // 장르 검색은 게임마다 장르를 확인하며 모으므로(서버의 Steam 호출 제한) 처음에는 일부만 나올 수 있다
      if (d.genre && d.items.length < d.pageSize && d.page + 1 < d.totalPages) {
        statusBox.classList.remove('d-none');
        statusBox.appendChild(SP.el('div', {
          className: 'alert alert-info small py-2 mb-3',
          role: 'status',
          text: '처음 검색하는 장르는 게임마다 장르를 확인하면서 불러오기 때문에 일부만 먼저 표시됩니다. ' +
                '다음 페이지로 넘기거나 다시 검색하면 더 많은 게임이 표시됩니다.'
        }));
      }

      var parts = [];
      if (d.budgetKrw) parts.push('예산 ' + SP.krw(d.budgetKrw) + ' (약 $' + d.upperPriceUsd + ') 이하');
      if (d.q) parts.push('"' + d.q + '" 검색');
      if (d.genre) parts.push('장르 ' + d.genre);
      parts.push((d.page + 1) + ' / ' + Math.max(1, d.totalPages) + ' 페이지');
      info.textContent = parts.join(' · ');

      d.items.forEach(function (g) { grid.appendChild(card(g)); });
      SP.pagination(pager, d.page, d.totalPages, function (p) {
        state.page = p;
        load();
        window.scrollTo({ top: 0, behavior: 'smooth' });
      });
    });
  }

  function card(g) {
    var col = SP.el('div', { className: 'col-12 col-md-6 col-lg-3' });
    var a = SP.el('a', { className: 'game-card', href: SP.ctx + '/game?appId=' + encodeURIComponent(g.steamAppId), title: g.title });
    a.appendChild(SP.img(g.thumbUrl, g.title + ' 썸네일', 'thumb'));

    var body = SP.el('div', { className: 'body' });
    body.appendChild(SP.el('div', { className: 'title', text: g.title }));

    // 1줄: 메타크리틱 · 스팀 평가 · 달러가
    var meta = SP.el('div', { className: 'meta d-flex align-items-center gap-1 mb-2 text-truncate' });
    if (g.metacriticScore) {
      var cls = g.metacriticScore >= 75 ? '' : (g.metacriticScore >= 50 ? ' mid' : ' low');
      meta.appendChild(SP.el('span', { className: 'metacritic' + cls, title: '메타크리틱 점수', text: String(g.metacriticScore) }));
    }
    var metaText = [];
    if (g.steamRatingText) metaText.push(g.steamRatingText);
    metaText.push('$' + Number(g.salePriceUsd).toFixed(2));
    meta.appendChild(SP.el('span', { className: 'text-truncate', text: metaText.join(' · ') }));
    body.appendChild(meta);

    // 2줄: 할인율 + 정가 취소선 + 원화 환산가
    var discount = g.savingsPercent ? Math.round(Number(g.savingsPercent)) : 0;
    body.appendChild(SP.priceLine(discount,
      g.estimatedNormalPriceKrw !== null ? SP.krw(g.estimatedNormalPriceKrw) : null,
      '약 ' + SP.krw(g.estimatedPriceKrw)));

    a.appendChild(body);
    col.appendChild(a);
    return col;
  }

  load();
})();