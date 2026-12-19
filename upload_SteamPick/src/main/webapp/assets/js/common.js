/* SteamPick 공통 스크립트
 *  - fetch 래퍼 (CSRF 헤더 자동 첨부, {success, data, message} 응답 해석)
 *  - 화면 요소 생성 도우미 (사용자 입력은 항상 textContent 로 넣는다. innerHTML 사용 금지)
 */
var SP = (function () {
  'use strict';

  var ctx = document.body.getAttribute('data-ctx') || '';
  var loggedIn = document.body.getAttribute('data-logged-in') === 'true';
  var csrfMeta = document.querySelector('meta[name="csrf-token"]');
  var csrf = csrfMeta ? csrfMeta.getAttribute('content') : '';

  // api('/api/games?budget=20000') -> Promise<{ok, status, data, message}>
  function api(path, options) {
    var opt = options || {};
    var method = opt.method || 'GET';
    var init = { method: method, headers: { 'Accept': 'application/json' }, credentials: 'same-origin' };
    if (method !== 'GET') init.headers['X-CSRF-Token'] = csrf;
    if (opt.body !== undefined) {
      init.headers['Content-Type'] = 'application/json';
      init.body = JSON.stringify(opt.body);
    }
    return fetch(ctx + path, init)
      .then(function (res) {
        return res.json()
          .catch(function () { return null; })
          .then(function (json) {
            return {
              ok: res.ok && json !== null && json.success === true,
              status: res.status,
              data: json ? json.data : null,
              message: json && json.message ? json.message : '요청을 처리하지 못했습니다. (' + res.status + ')'
            };
          });
      })
      .catch(function () {
        return { ok: false, status: 0, data: null, message: '서버에 연결할 수 없습니다. 네트워크를 확인해 주세요.' };
      });
  }

  // el('a', {className: 'x', href: '...', text: '제목'}, child1, child2)
  function el(tag, props) {
    var node = document.createElement(tag);
    var p = props || {};
    Object.keys(p).forEach(function (k) {
      var v = p[k];
      if (v === null || v === undefined) return;
      if (k === 'text') node.textContent = v;
      else if (k === 'className') node.className = v;
      else if (k === 'dataset') Object.keys(v).forEach(function (d) { node.dataset[d] = v[d]; });
      else if (k.indexOf('aria') === 0 || k === 'role' || k === 'for') node.setAttribute(k === 'for' ? 'for' : k.replace(/([A-Z])/g, '-$1').toLowerCase(), v);
      else node[k] = v;
    });
    for (var i = 2; i < arguments.length; i++) {
      var c = arguments[i];
      if (c === null || c === undefined || c === false) continue;
      node.appendChild(typeof c === 'string' ? document.createTextNode(c) : c);
    }
    return node;
  }

  function clear(node) {
    while (node.firstChild) node.removeChild(node.firstChild);
  }

  function num(n) {
    return Number(n).toLocaleString('ko-KR');
  }

  function krw(n) {
    return (n === null || n === undefined) ? '-' : num(n) + '원';
  }

  // 상태 표시: type = loading | empty | error
  function status(container, type, message) {
    clear(container);
    if (!type) { container.classList.add('d-none'); return; }
    container.classList.remove('d-none');
    var box = el('div', { className: 'sp-status' + (type === 'error' ? ' error' : ''), role: type === 'error' ? 'alert' : 'status' });
    if (type === 'loading') {
      box.appendChild(el('div', { className: 'spinner-border spinner-border-sm me-2', ariaHidden: 'true' }));
      box.appendChild(document.createTextNode(message || '불러오는 중...'));
    } else {
      box.appendChild(document.createTextNode(message));
    }
    container.appendChild(box);
  }

  // 별점 ★★★★☆
  function stars(rating) {
    var wrap = el('span', { className: 'stars', ariaLabel: '평점 ' + rating + '점' });
    var r = Math.round(Number(rating));
    for (var i = 1; i <= 5; i++) {
      wrap.appendChild(el('span', { className: i <= r ? '' : 'off', text: '★' }));
    }
    return wrap;
  }

  // 스팀 스타일 가격 블록 (할인율 뱃지 + 정가 취소선 + 현재가)
  function priceLine(discount, orig, final) {
    var line = el('div', { className: 'price-line' });
    var hasSale = discount && discount > 0;
    if (hasSale) line.appendChild(el('div', { className: 'discount-badge', text: '-' + discount + '%' }));
    var stack = el('div', { className: 'price-stack' + (hasSale ? '' : ' solo') });
    if (hasSale && orig) stack.appendChild(el('span', { className: 'orig', text: orig }));
    stack.appendChild(el('span', { className: 'final' + (hasSale ? '' : ' no-sale'), text: final }));
    line.appendChild(stack);
    return line;
  }

  // 이미지 (주소가 없거나 로드에 실패하면 같은 크기의 "이미지 없음" 박스로 교체)
  function img(src, alt, className) {
    function fallback() {
      return el('div', { className: (className || '') + ' img-fallback', role: 'img', ariaLabel: alt || '이미지 없음', text: '이미지 없음' });
    }
    if (!src) return fallback();
    var i = el('img', { className: className || '', alt: alt || '', loading: 'lazy' });
    i.addEventListener('error', function () {
      if (i.parentNode) i.parentNode.replaceChild(fallback(), i);
    });
    i.src = src;
    return i;
  }

  // 페이지네이션 (page: 0부터)
  function pagination(container, page, totalPages, onMove) {
    clear(container);
    if (!totalPages || totalPages <= 1) return;
    var ul = el('ul', { className: 'pagination justify-content-center flex-wrap' });
    function item(label, target, disabled, active, aria) {
      var li = el('li', { className: 'page-item' + (disabled ? ' disabled' : '') + (active ? ' active' : '') });
      var btn = el('button', { type: 'button', className: 'page-link', text: label, ariaLabel: aria || null });
      if (active) btn.setAttribute('aria-current', 'page');
      if (!disabled && !active) btn.addEventListener('click', function () { onMove(target); });
      li.appendChild(btn);
      ul.appendChild(li);
    }
    item('‹', page - 1, page <= 0, false, '이전 페이지');
    var start = Math.max(0, page - 2);
    var end = Math.min(totalPages - 1, page + 2);
    if (start > 0) { item('1', 0); if (start > 1) item('…', 0, true); }
    for (var p = start; p <= end; p++) item(String(p + 1), p, false, p === page);
    if (end < totalPages - 1) { if (end < totalPages - 2) item('…', 0, true); item(String(totalPages), totalPages - 1); }
    item('›', page + 1, page >= totalPages - 1, false, '다음 페이지');
    container.appendChild(ul);
  }

  // 숫자만 남기기 ("20,000원" -> "20000")
  function digits(s) {
    return String(s || '').replace(/[^0-9]/g, '');
  }

  // 메인·찜 목록에서 같은 예산을 쓰도록 브라우저에 저장
  function savedBudget(value) {
    try {
      if (value === undefined) return localStorage.getItem('sp_budget') || '';
      if (value) localStorage.setItem('sp_budget', value);
      else localStorage.removeItem('sp_budget');
    } catch (e) { /* 저장소 사용 불가 */ }
    return value;
  }

  return {
    ctx: ctx, loggedIn: loggedIn, api: api, el: el, clear: clear, num: num, krw: krw,
    status: status, stars: stars, priceLine: priceLine, img: img, pagination: pagination,
    digits: digits, savedBudget: savedBudget
  };
})();
