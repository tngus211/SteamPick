/* 찜 목록: 찜한 게임 카드 + 총액 vs 예산 비교 + 찜 해제 */
(function () {
  'use strict';

  var form = document.getElementById('budgetForm');
  var budgetInput = document.getElementById('favBudget');
  var summary = document.getElementById('summary');
  var statusBox = document.getElementById('favStatus');
  var grid = document.getElementById('favGrid');

  var saved = SP.digits(SP.savedBudget());
  budgetInput.value = saved ? SP.num(saved) : '';

  budgetInput.addEventListener('input', function () {
    var d = SP.digits(budgetInput.value).slice(0, 8);
    budgetInput.value = d ? SP.num(d) : '';
  });
  form.addEventListener('submit', function (e) {
    e.preventDefault();
    SP.savedBudget(SP.digits(budgetInput.value));
    load();
  });

  function load() {
    var budget = SP.digits(budgetInput.value);
    SP.clear(grid);
    SP.clear(summary);
    SP.status(statusBox, 'loading', '찜 목록을 불러오는 중...');

    SP.api('/api/favorites' + (budget ? '?budget=' + budget : '')).then(function (res) {
      if (res.status === 401) {
        location.href = SP.ctx + '/member/login?redirect=' + encodeURIComponent(SP.ctx + '/favorites');
        return;
      }
      if (!res.ok) {
        SP.status(statusBox, 'error', res.message);
        return;
      }
      var d = res.data;
      renderSummary(d);
      if (!d.items.length) {
        SP.status(statusBox, 'empty', '아직 찜한 게임이 없습니다. 게임 상세 페이지에서 ♡ 찜하기를 눌러 보세요.');
        return;
      }
      SP.status(statusBox, null);
      d.items.forEach(function (f) { grid.appendChild(card(f)); });
    });
  }

  // "찜한 게임 총 41,500원 / 예산 30,000원 → 11,500원 초과"
  function renderSummary(d) {
    SP.clear(summary);
    summary.appendChild(document.createTextNode('찜한 게임 ' + d.items.length + '개 · 총 '));
    summary.appendChild(SP.el('strong', { className: 'text-white', text: SP.krw(d.totalKrw) }));
    if (d.budgetKrw !== null) {
      summary.appendChild(document.createTextNode(' / 예산 ' + SP.krw(d.budgetKrw) + ' → '));
      if (d.overBudgetKrw > 0) {
        summary.appendChild(SP.el('span', { className: 'over', text: SP.krw(d.overBudgetKrw) + ' 초과' }));
      } else {
        summary.appendChild(SP.el('span', { className: 'under', text: SP.krw(-d.overBudgetKrw) + ' 남음' }));
      }
    } else {
      summary.appendChild(SP.el('div', { className: 'text-muted small', text: '예산을 입력하면 찜한 게임 총액과 비교합니다.' }));
    }
    if (d.unknownCount > 0) {
      summary.appendChild(SP.el('div', { className: 'text-muted small', text: '가격 정보가 없는 게임 ' + d.unknownCount + '개는 총액에서 제외했습니다.' }));
    }
  }

  function card(f) {
    var col = SP.el('div', { className: 'col-12 col-md-6 col-lg-3' });
    var box = SP.el('div', { className: 'game-card fav-card' });
    var link = SP.el('a', { href: SP.ctx + '/game?appId=' + encodeURIComponent(f.appId), title: f.title });
    link.appendChild(SP.img(f.imageUrl, f.title + ' 이미지', 'thumb'));
    box.appendChild(link);

    var body = SP.el('div', { className: 'body' });
    body.appendChild(SP.el('a', { className: 'title d-block', href: SP.ctx + '/game?appId=' + encodeURIComponent(f.appId), text: f.title }));

    var row = SP.el('div', { className: 'd-flex justify-content-between align-items-end gap-2' });
    var removeBtn = SP.el('button', { type: 'button', className: 'btn btn-sm btn-outline-sp', text: '찜 해제' });
    removeBtn.addEventListener('click', function () {
      removeBtn.disabled = true;
      SP.api('/api/favorites/' + encodeURIComponent(f.appId), { method: 'DELETE' }).then(function (res) {
        if (!res.ok && res.status !== 404) {
          removeBtn.disabled = false;
          alert(res.message);
          return;
        }
        load();   // 총액 다시 계산
      });
    });
    row.appendChild(removeBtn);

    var priceText;
    var note = '';
    if (f.priceSource === 'free') priceText = '무료';
    else if (f.priceKrw === null) priceText = '가격 정보 없음';
    else {
      priceText = (f.priceSource === 'estimate' ? '약 ' : '') + SP.krw(f.priceKrw);
      note = f.priceSource === 'steam' ? '스팀 한국가' : '달러 환산가';
    }
    var priceWrap = SP.el('div', { className: 'text-end' });
    var origText = f.normalPriceKrw && f.normalPriceKrw > (f.priceKrw || 0)
      ? (f.priceSource === 'estimate' ? '약 ' : '') + SP.krw(f.normalPriceKrw) : null;
    priceWrap.appendChild(SP.priceLine(f.discountPercent || 0, origText, priceText));
    if (note) priceWrap.appendChild(SP.el('div', { className: 'meta mt-1', text: note }));
    row.appendChild(priceWrap);

    body.appendChild(row);
    box.appendChild(body);
    col.appendChild(box);
    return col;
  }

  load();
})();
