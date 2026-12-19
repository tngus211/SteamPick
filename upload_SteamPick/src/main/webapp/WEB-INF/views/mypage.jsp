<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="마이페이지" />
<%@ include file="common/header.jsp" %>
<c:set var="me" value="${sessionScope.loginMember}" />

<h1 class="h4 mb-3">마이페이지</h1>

<section class="sp-panel mb-4">
  <dl class="row mb-0">
    <dt class="col-sm-2 text-muted fw-normal">아이디</dt><dd class="col-sm-10"><c:out value="${me.userId}"/></dd>
    <dt class="col-sm-2 text-muted fw-normal">이름</dt><dd class="col-sm-10"><c:out value="${me.name}"/></dd>
    <dt class="col-sm-2 text-muted fw-normal">이메일</dt><dd class="col-sm-10"><c:out value="${me.email}"/></dd>
    <dt class="col-sm-2 text-muted fw-normal">가입일</dt><dd class="col-sm-10 mb-0"><c:out value="${me.createdAt}"/></dd>
  </dl>
</section>

<h2 class="sp-section-title">내가 쓴 리뷰 <span class="text-muted small">(${empty myReviews ? 0 : myReviews.size()}개)</span></h2>
<c:choose>
  <c:when test="${not empty loadError}">
    <div class="sp-status error" role="alert"><c:out value="${loadError}"/></div>
  </c:when>
  <c:when test="${empty myReviews}">
    <div class="sp-status">아직 작성한 리뷰가 없습니다. <a href="${ctx}/main">게임 둘러보기</a></div>
  </c:when>
  <c:otherwise>
    <div class="table-responsive">
      <table class="table table-sp align-middle">
        <thead>
          <tr><th scope="col">게임</th><th scope="col" style="width:120px">평점</th><th scope="col">내용</th><th scope="col" style="width:150px">작성일</th><th scope="col" style="width:130px"><span class="visually-hidden">관리</span></th></tr>
        </thead>
        <tbody>
          <c:forEach var="r" items="${myReviews}">
            <tr>
              <td><a href="${ctx}/game?appId=${r.steamAppId}#reviews"><c:out value="${r.gameTitle}"/></a></td>
              <td>
                <span class="stars" aria-label="평점 ${r.rating}점"><c:forEach begin="1" end="5" var="i"><span class="${i <= r.rating ? '' : 'off'}">★</span></c:forEach></span>
              </td>
              <td style="white-space:pre-wrap; word-break:break-word"><c:out value="${r.content}"/></td>
              <td class="small text-muted"><c:out value="${r.createdAt}"/><c:if test="${r.edited}"><br>(수정됨)</c:if></td>
              <td class="text-nowrap">
                <%-- 수정은 별점·내용 입력 폼이 있는 상세 페이지 리뷰 영역에서 --%>
                <a class="btn btn-sm btn-outline-sp" href="${ctx}/game?appId=${r.steamAppId}#reviews">수정</a>
                <button type="button" class="btn btn-sm btn-outline-danger" data-delete-review="${r.reviewId}">삭제</button>
              </td>
            </tr>
          </c:forEach>
        </tbody>
      </table>
    </div>
  </c:otherwise>
</c:choose>

<h2 class="sp-section-title">회원 탈퇴</h2>
<section class="sp-panel">
  <p class="small text-muted">탈퇴하면 찜 목록과 작성한 리뷰가 모두 삭제되며 되돌릴 수 없습니다. 본인 확인을 위해 비밀번호를 다시 입력해 주세요.</p>
  <form method="post" action="${ctx}/member/withdraw" class="row g-2 align-items-end"
        onsubmit="return confirm('정말 탈퇴하시겠습니까? 이 작업은 되돌릴 수 없습니다.');">
    <input type="hidden" name="_csrf" value="${fn:escapeXml(csrf)}">
    <div class="col-md-4">
      <label for="withdrawPw" class="form-label">비밀번호 확인</label>
      <input type="password" id="withdrawPw" name="password" class="form-control" required maxlength="64" autocomplete="current-password">
    </div>
    <div class="col-md-5">
      <div class="form-check">
        <input class="form-check-input" type="checkbox" id="agree" name="agree" required>
        <label class="form-check-label small" for="agree">위 안내를 확인했으며 탈퇴에 동의합니다.</label>
      </div>
    </div>
    <div class="col-md-3 d-grid">
      <button type="submit" class="btn btn-outline-danger">회원 탈퇴</button>
    </div>
  </form>
</section>

<script src="${ctx}/assets/js/mypage.js?v=${assetVersion}" defer></script>
<%@ include file="common/footer.jsp" %>
