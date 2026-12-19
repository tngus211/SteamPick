/* 게임 상세: 상세 정보 표시, 찜 토글, 리뷰 목록·작성·수정·삭제 */
(function () {
  'use strict';

  var root = document.getElementById('detailRoot');
  var appId = root.getAttribute('data-app-id');
  var $ = function (id) { return document.getElementById(id); };

  var state = { favorited: false, loggedIn: SP.loggedIn, reviewPage: 0 };

  function loginUrl() {
    return SP.ctx + '/member/login?redirect=' + encodeURIComponent(SP.ctx + '/game?appId=' + appId);
  }

  // ===================== 상세 =====================

  function loadDetail() {
    SP.status($('detailStatus'), 'loading', '게임 정보를 불러오는 중...');
    SP.api('/api/games/' + encodeURIComponent(appId)).then(function (res) {
      if (!res.ok) {
        SP.status($('detailStatus'), 'error', res.message);
        return;
      }
      SP.status($('detailStatus'), null);
      renderDetail(res.data);
      $('detail').classList.remove('d-none');
      loadReviews(0);
      // 마이페이지의 "수정" 링크(#reviews)로 들어오면 리뷰 영역으로 이동
      if (location.hash === '#reviews') $('reviews').scrollIntoView();
    });
  }

  function renderDetail(d) {
    var g = d.game;
    document.title = g.title + ' | SteamPick';
    state.favorited = d.favorited;
    state.loggedIn = d.loggedIn;

    var hero = $('heroImg');
    var newHero = SP.img(g.headerImageUrl || g.thumbUrl, g.title + ' 대표 이미지', 'detail-hero');
    newHero.id = 'heroImg';
    hero.parentNode.replaceChild(newHero, hero);

    $('gameTitle').textContent = g.title;

    var genres = $('genres');
    SP.clear(genres);
    if (g.genres && g.genres.length) {
      g.genres.forEach(function (name) { genres.appendChild(SP.el('span', { className: 'genre-tag', text: name })); });
    } else {
      genres.appendChild(SP.el('span', { className: 'text-muted small', text: '장르 정보 없음' }));
    }

    // 스팀 원화 가격
    var krw = $('krwPrice');
    SP.clear(krw);
    if (g.free) {
      krw.appendChild(SP.el('span', { className: 'big', text: '무료' }));
    } else if (g.steamPriceKrw !== null) {
      var disc = g.steamDiscountPercent || 0;
      if (disc > 0 && g.steamNormalPriceKrw) {
        krw.appendChild(SP.el('span', { className: 'discount-badge d-inline-block me-2 align-middle', text: '-' + disc + '%' }));
        krw.appendChild(SP.el('span', { className: 'orig', text: SP.krw(g.steamNormalPriceKrw) }));
        krw.appendChild(SP.el('span', { className: 'big sale', text: SP.krw(g.steamPriceKrw) }));
      } else {
        krw.appendChild(SP.el('span', { className: 'big', text: SP.krw(g.steamPriceKrw) }));
      }
    } else {
      krw.appendChild(SP.el('span', { className: 'text-muted', text: '한국 스팀 가격 정보 없음' }));
    }

    // CheapShark 달러가 (참고)
    var usd = $('usdPrice');
    if (g.salePriceUsd !== null) {
      var text = 'CheapShark 참고가: $' + Number(g.salePriceUsd).toFixed(2);
      if (g.normalPriceUsd !== null && Number(g.normalPriceUsd) > Number(g.salePriceUsd)) {
        text += ' (정가 $' + Number(g.normalPriceUsd).toFixed(2) + ', -' + Math.round(Number(g.savingsPercent)) + '%)';
      }
      text += ' · 환산 약 ' + SP.krw(g.estimatedPriceKrw) + ' (1달러 = ' + SP.num(d.exchangeRate) + '원)';
      if (g.metacriticScore) text += ' · 메타크리틱 ' + g.metacriticScore;
      usd.textContent = text;
    } else {
      usd.textContent = '현재 CheapShark 스팀 딜 정보가 없습니다.';
    }

    renderVerdict(g);

    if (d.buyUrl) {
      $('buyBtn').href = d.buyUrl;
      $('buyBtn').classList.remove('d-none');
    }
    $('steamBtn').href = d.steamUrl;

    renderAvg(d.reviewCount, d.avgRating);
    renderFav();

    if (d.notice) {
      $('notice').textContent = d.notice;
      $('notice').classList.remove('d-none');
    }

    $('description').textContent = g.shortDescription || '게임 설명이 없습니다.';

    var shots = $('shots');
    SP.clear(shots);
    if (!g.screenshots || !g.screenshots.length) {
      $('shotSection').classList.add('d-none');
    } else {
      g.screenshots.forEach(function (url, i) {
        var col = SP.el('div', { className: 'col-6 col-md-4' });
        var a = SP.el('a', { href: url, target: '_blank', rel: 'noopener noreferrer', title: '크게 보기' });
        a.appendChild(SP.img(url, g.title + ' 스크린샷 ' + (i + 1), 'shot'));
        col.appendChild(a);
        shots.appendChild(col);
      });
    }
  }

  // 역대 최저가 vs 지금 가격
  var VERDICT_LABEL = { best: '역대 최저가', near: '최저가 근처', wait: '기다려 보기' };
  function renderVerdict(g) {
    var box = $('verdictBox');
    if (!g.cheapestPriceUsd || g.free) { box.classList.add('d-none'); return; }   // 무료 게임은 비교할 필요 없음
    box.classList.remove('d-none');
    var badge = $('verdictBadge');
    if (g.priceVerdict) {
      badge.textContent = VERDICT_LABEL[g.priceVerdict];
      badge.className = 'verdict-badge ' + g.priceVerdict;
      box.className = 'verdict-box mb-3 ' + g.priceVerdict;
      $('verdictText').textContent = g.priceVerdictText;
    } else {
      badge.textContent = '참고';
      badge.className = 'verdict-badge';
      $('verdictText').textContent = '현재 가격 정보가 없어 비교할 수 없습니다.';
    }
    // 같은 기준(CheapShark 달러 가격)으로 현재가와 역대 최저가를 나란히 표시
    $('lowestText').textContent =
      (g.salePriceUsd !== null ? '현재 $' + Number(g.salePriceUsd).toFixed(2) + ' · ' : '') +
      '역대 최저 $' + Number(g.cheapestPriceUsd).toFixed(2) +
      (g.cheapestPriceDate ? ' (' + g.cheapestPriceDate + ')' : '') +
      ' · CheapShark 달러 가격 기준';
  }

  function renderAvg(count, avg) {
    var box = $('avgRating');
    SP.clear(box);
    if (!count) {
      box.textContent = '리뷰 없음';
      return;
    }
    box.appendChild(SP.stars(avg));
    box.appendChild(document.createTextNode(' ' + Number(avg).toFixed(1) + ' / 5 (' + count + '개)'));
  }

  // ===================== 찜 =====================

  function renderFav() {
    var btn = $('favBtn');
    btn.textContent = state.favorited ? '♥ 찜 해제' : '♡ 찜하기';
    btn.className = 'btn ' + (state.favorited ? 'btn-fav-on' : 'btn-outline-sp');
    btn.setAttribute('aria-pressed', state.favorited ? 'true' : 'false');
  }

  $('favBtn').addEventListener('click', function () {
    if (!state.loggedIn) {
      location.href = loginUrl();
      return;
    }
    var btn = $('favBtn');
    btn.disabled = true;
    var req = state.favorited
      ? SP.api('/api/favorites/' + encodeURIComponent(appId), { method: 'DELETE' })
      : SP.api('/api/favorites', { method: 'POST', body: { appId: Number(appId) } });
    req.then(function (res) {
      btn.disabled = false;
      if (res.status === 401) { location.href = loginUrl(); return; }
      if (res.ok) {
        state.favorited = !state.favorited;
      } else if (res.status === 409) {
        state.favorited = true;     // 이미 찜한 상태
      } else {
        alert(res.message);
      }
      renderFav();
    });
  });

  // ===================== 리뷰 =====================

  function loadReviews(page) {
    state.reviewPage = page;
    var list = $('reviewList');
    SP.clear(list);
    SP.status($('reviewStatus'), 'loading', '리뷰를 불러오는 중...');

    SP.api('/api/games/' + encodeURIComponent(appId) + '/reviews?page=' + page).then(function (res) {
      if (!res.ok) {
        SP.status($('reviewStatus'), 'error', res.message);
        return;
      }
      var d = res.data;
      // 마지막 페이지의 리뷰를 지워서 빈 페이지가 되면 앞 페이지로
      if (!d.items.length && page > 0) { loadReviews(page - 1); return; }

      $('reviewCount').textContent = d.reviewCount ? '(' + d.reviewCount + '개 · 평균 ' + Number(d.avgRating).toFixed(1) + '점)' : '';
      renderAvg(d.reviewCount, d.avgRating);
      toggleForm(d.hasMyReview);

      if (!d.items.length) {
        SP.status($('reviewStatus'), 'empty', '아직 리뷰가 없습니다. 첫 리뷰를 남겨 보세요.');
      } else {
        SP.status($('reviewStatus'), null);
        d.items.forEach(function (r) { list.appendChild(reviewItem(r)); });
      }
      SP.pagination($('reviewPager'), d.page, d.totalPages, loadReviews);
    });
  }

  function toggleForm(hasMine) {
    var form = $('reviewForm');
    if (!form) return;   // 비로그인
    form.classList.toggle('d-none', hasMine);
    $('reviewDone').classList.toggle('d-none', !hasMine);
  }

  function reviewItem(r) {
    var li = SP.el('li', { className: 'review-item' + (r.mine ? ' mine' : '') });
    var head = SP.el('div', { className: 'd-flex justify-content-between align-items-start gap-2 flex-wrap' });
    var left = SP.el('div');
    left.appendChild(SP.stars(r.rating));
    left.appendChild(SP.el('strong', { className: 'ms-2 text-white', text: r.writerName }));
    if (r.mine) left.appendChild(SP.el('span', { className: 'badge bg-secondary ms-2', text: '내 리뷰' }));
    left.appendChild(SP.el('span', { className: 'text-muted small ms-2', text: r.createdAt + (r.edited ? ' (수정됨)' : '') }));
    head.appendChild(left);

    var body = SP.el('div');
    body.appendChild(SP.el('p', { className: 'content', text: r.content }));   // textContent → 스크립트도 글자 그대로

    if (r.mine) {
      var actions = SP.el('div', { className: 'd-flex gap-1' });
      var editBtn = SP.el('button', { type: 'button', className: 'btn btn-sm btn-outline-sp', text: '수정' });
      var delBtn = SP.el('button', { type: 'button', className: 'btn btn-sm btn-outline-danger', text: '삭제' });
      editBtn.addEventListener('click', function () { openEditor(r, body); });
      delBtn.addEventListener('click', function () { removeReview(r, delBtn); });
      actions.appendChild(editBtn);
      actions.appendChild(delBtn);
      head.appendChild(actions);
    }
    li.appendChild(head);
    li.appendChild(body);
    return li;
  }

  function openEditor(r, body) {
    SP.clear(body);
    var sel = SP.el('select', { className: 'form-select form-select-sm', ariaLabel: '평점' });
    for (var i = 5; i >= 1; i--) {
      var opt = SP.el('option', { value: String(i), text: i + '점' });
      if (i === r.rating) opt.selected = true;
      sel.appendChild(opt);
    }
    var ta = SP.el('textarea', { className: 'form-control form-control-sm mt-2', rows: 3, maxLength: 1000, ariaLabel: '리뷰 내용' });
    ta.value = r.content;
    var msg = SP.el('span', { className: 'small text-danger me-auto', role: 'status' });
    var save = SP.el('button', { type: 'button', className: 'btn btn-sm btn-sp', text: '저장' });
    var cancel = SP.el('button', { type: 'button', className: 'btn btn-sm btn-outline-sp', text: '취소' });
    var row = SP.el('div', { className: 'd-flex gap-1 mt-2 align-items-center' }, msg, cancel, save);

    var wrap = SP.el('div', { className: 'mt-2' });
    var selWrap = SP.el('div', { style: 'max-width:140px' }, sel);
    wrap.appendChild(selWrap);
    wrap.appendChild(ta);
    wrap.appendChild(row);
    body.appendChild(wrap);
    ta.focus();

    cancel.addEventListener('click', function () { loadReviews(state.reviewPage); });
    save.addEventListener('click', function () {
      var content = ta.value.trim();
      if (!content) { msg.textContent = '리뷰 내용을 입력하세요.'; return; }
      save.disabled = true;
      SP.api('/api/reviews/' + r.reviewId, { method: 'PUT', body: { rating: Number(sel.value), content: content } })
        .then(function (res) {
          save.disabled = false;
          if (res.status === 401) { location.href = loginUrl(); return; }
          if (!res.ok) { msg.textContent = res.message; return; }
          loadReviews(state.reviewPage);
        });
    });
  }

  function removeReview(r, btn) {
    if (!confirm('리뷰를 삭제할까요? 삭제한 리뷰는 되돌릴 수 없습니다.')) return;
    btn.disabled = true;
    SP.api('/api/reviews/' + r.reviewId, { method: 'DELETE' }).then(function (res) {
      btn.disabled = false;
      if (res.status === 401) { location.href = loginUrl(); return; }
      if (!res.ok) { alert(res.message); return; }
      loadReviews(state.reviewPage);
    });
  }

  // 리뷰 작성 폼 (로그인 시에만 존재)
  var form = $('reviewForm');
  if (form) {
    var content = $('reviewContent');
    var formMsg = $('reviewFormMsg');
    content.addEventListener('input', function () {
      $('reviewLen').textContent = '(' + content.value.length + '/1000)';
    });
    form.addEventListener('submit', function (e) {
      e.preventDefault();
      var text = content.value.trim();
      formMsg.className = 'small text-danger';
      if (!text) { formMsg.textContent = '리뷰 내용을 입력하세요.'; content.focus(); return; }
      var submitBtn = form.querySelector('button[type="submit"]');
      submitBtn.disabled = true;
      formMsg.textContent = '';
      SP.api('/api/reviews', { method: 'POST', body: { appId: Number(appId), rating: Number($('reviewRating').value), content: text } })
        .then(function (res) {
          submitBtn.disabled = false;
          if (res.status === 401) { location.href = loginUrl(); return; }
          if (!res.ok) { formMsg.textContent = res.message; return; }
          content.value = '';
          $('reviewLen').textContent = '(0/1000)';
          formMsg.className = 'small text-success';
          formMsg.textContent = res.message;
          loadReviews(0);
        });
    });
  }

  loadDetail();
})();
