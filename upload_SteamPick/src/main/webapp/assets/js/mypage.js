/* 마이페이지: 내 리뷰 바로 삭제 (DELETE /api/reviews/{id}) */
(function () {
  'use strict';

  document.querySelectorAll('[data-delete-review]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      if (!confirm('리뷰를 삭제할까요? 삭제한 리뷰는 되돌릴 수 없습니다.')) return;
      var id = btn.getAttribute('data-delete-review');
      btn.disabled = true;
      SP.api('/api/reviews/' + encodeURIComponent(id), { method: 'DELETE' }).then(function (res) {
        if (res.status === 401) {
          location.href = SP.ctx + '/member/login?redirect=' + encodeURIComponent(SP.ctx + '/mypage');
          return;
        }
        if (!res.ok) {
          btn.disabled = false;
          alert(res.message);
          return;
        }
        location.reload();   // 리뷰 개수·목록 다시 표시
      });
    });
  });
})();
