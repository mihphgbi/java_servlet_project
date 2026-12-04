<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="resendFormUrl" value="/email-verifications/resend" />
<%@ include file="../partials/customer-header.jspf" %>

<section class="auth-section verification-section py-5">
  <div class="container py-lg-4">
    <div class="verification-card mx-auto">
      <span class="verification-mark" aria-hidden="true">S</span>
      <p class="eyebrow justify-content-center mb-2">Email verification</p>
      <h1>Gửi lại email xác minh</h1>
      <p class="verification-copy">
        Nhập email bạn đã dùng để đăng ký. Nếu tài khoản đang chờ xác minh,
        Serein sẽ gửi một liên kết mới có hiệu lực trong 24 giờ.
      </p>

      <c:if test="${not empty resendError}">
        <div class="alert alert-danger text-start" role="alert"><c:out value="${resendError}" /></div>
      </c:if>

      <form action="${resendFormUrl}" method="post" accept-charset="UTF-8" novalidate>
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">
        <div class="mb-3 text-start">
          <label for="email" class="form-label">Email</label>
          <input id="email" name="email" type="email" class="form-control form-control-lg"
                 value="<c:out value='${email}' />" autocomplete="email" maxlength="255"
                 placeholder="ban@example.com" required autofocus>
        </div>
        <button class="btn btn-brand btn-lg w-100" type="submit">Gửi liên kết mới</button>
      </form>

      <a class="verification-back-link" href="${loginUrl}">Quay lại đăng nhập</a>
    </div>
  </div>
</section>

<%@ include file="../partials/customer-footer.jspf" %>
