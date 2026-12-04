<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="verificationConfirmUrl" value="/email-verifications/confirm" />
<%@ include file="../partials/customer-header.jspf" %>

<section class="auth-section verification-section py-5">
  <div class="container py-lg-4">
    <div class="verification-card mx-auto">
      <span class="verification-mark" aria-hidden="true">S</span>

      <c:choose>
        <c:when test="${verificationUnavailable}">
          <p class="eyebrow justify-content-center mb-2">Tạm gián đoạn</p>
          <h1>Chưa thể xác minh lúc này.</h1>
          <p class="verification-copy">Hệ thống đang tạm gián đoạn. Vui lòng mở lại liên kết sau ít phút.</p>
          <a class="btn btn-outline-store" href="${loginUrl}">Quay lại đăng nhập</a>
        </c:when>
        <c:when test="${verificationFailed}">
          <p class="eyebrow justify-content-center mb-2">Liên kết không hợp lệ</p>
          <h1>Liên kết đã hết hạn hoặc đã được sử dụng.</h1>
          <p class="verification-copy">Bạn có thể yêu cầu Serein gửi một liên kết xác minh mới.</p>
          <a class="btn btn-brand" href="${verificationResendUrl}">Gửi lại email xác minh</a>
        </c:when>
        <c:otherwise>
          <p class="eyebrow justify-content-center mb-2">Xác minh tài khoản</p>
          <h1>Chỉ còn một bước nữa.</h1>
          <p class="verification-copy">
            Xác nhận email để kích hoạt quyền đăng nhập cho tài khoản Serein của bạn.
          </p>
          <form action="${verificationConfirmUrl}" method="post" accept-charset="UTF-8"
                data-verification-form hidden>
            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">
            <input type="hidden" name="token" value="" data-verification-token>
            <button class="btn btn-brand btn-lg w-100" type="submit">Xác minh email</button>
          </form>
          <p class="verification-client-error mb-0" data-verification-error hidden>
            Liên kết xác minh không hợp lệ. Vui lòng yêu cầu một liên kết mới.
          </p>
          <noscript>
            <p class="verification-client-error mb-0">
              Vui lòng bật JavaScript để đọc mã xác minh an toàn từ liên kết email.
            </p>
          </noscript>
        </c:otherwise>
      </c:choose>
    </div>
  </div>
</section>

<%@ include file="../partials/customer-footer.jspf" %>
