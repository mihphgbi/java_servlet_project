<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="../partials/header.jspf" %>

<section class="account-section section-space">
  <div class="container">
    <div class="account-header mb-4 mb-lg-5">
      <p class="eyebrow mb-2">Góc của bạn</p>
      <h1>Xin chào, <c:out value="${sessionScope.authenticatedUser.fullName}" />!</h1>
      <p class="mb-0">Đây là thông tin tài khoản đang đăng nhập trên Serein.</p>
    </div>

    <div class="row g-4">
      <div class="col-lg-4">
        <div class="profile-card h-100">
          <div class="profile-avatar" aria-hidden="true">
            <c:out value="${fn:substring(sessionScope.authenticatedUser.fullName, 0, 1)}" />
          </div>
          <h2><c:out value="${sessionScope.authenticatedUser.fullName}" /></h2>
          <p><c:out value="${sessionScope.authenticatedUser.email}" /></p>
          <span class="verified-badge"><span aria-hidden="true">✓</span> Đã xác minh</span>
        </div>
      </div>
      <div class="col-lg-8">
        <div class="account-details h-100">
          <div class="d-flex justify-content-between align-items-center gap-3 mb-4">
            <div>
              <p class="eyebrow mb-1">Thông tin</p>
              <h2 class="mb-0">Hồ sơ tài khoản</h2>
            </div>
            <span class="brand-stamp" aria-hidden="true">S</span>
          </div>
          <dl class="account-list mb-0">
            <div><dt>Họ và tên</dt><dd><c:out value="${sessionScope.authenticatedUser.fullName}" /></dd></div>
            <div><dt>Email</dt><dd><c:out value="${sessionScope.authenticatedUser.email}" /></dd></div>
            <div>
              <dt>Vai trò</dt>
              <dd>
                <c:choose>
                  <c:when test="${sessionScope.authenticatedUser.role == 'ADMIN'}">Quản trị viên</c:when>
                  <c:when test="${sessionScope.authenticatedUser.role == 'STAFF'}">Nhân viên</c:when>
                  <c:otherwise>Khách hàng</c:otherwise>
                </c:choose>
              </dd>
            </div>
          </dl>
          <div class="account-note mt-4">
            <span aria-hidden="true">✦</span>
            Chức năng chỉnh sửa hồ sơ sẽ được bổ sung ở lát cắt chức năng tiếp theo.
          </div>
        </div>
      </div>
    </div>
  </div>
</section>

<%@ include file="../partials/footer.jspf" %>
