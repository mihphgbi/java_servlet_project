<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="loginFormUrl" value="/login" />
<%@ include file="../partials/header.jspf" %>

<section class="auth-section py-5">
  <div class="container py-lg-4">
    <div class="auth-shell row g-0 overflow-hidden">
      <div class="col-lg-6 auth-art-panel">
        <div class="auth-art-content">
          <p class="eyebrow mb-2">Welcome back</p>
          <h1>Trở lại với bộ sưu tập của bạn.</h1>
          <p>Đăng nhập để truy cập khu vực tài khoản tại Serein.</p>
        </div>
        <div class="auth-media-placeholder" aria-hidden="true"></div>
      </div>

      <div class="col-lg-6 auth-form-panel">
        <div class="auth-form-wrap">
          <div class="mb-4">
            <p class="eyebrow mb-2">Tài khoản Serein</p>
            <h2>Đăng nhập</h2>
            <p class="text-secondary mb-0">Nhập email và mật khẩu của bạn.</p>
          </div>

          <c:if test="${not empty loginError}">
            <div class="alert alert-danger border-0" role="alert"><c:out value="${loginError}" /></div>
          </c:if>

          <form action="${loginFormUrl}" method="post" accept-charset="UTF-8" novalidate>
            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">

            <div class="mb-3">
              <label for="email" class="form-label">Email</label>
              <input id="email" name="email" type="email" class="form-control form-control-lg ${not empty validationErrors.email ? 'is-invalid' : ''}"
                     value="<c:out value='${email}' />" autocomplete="email" maxlength="255"
                     placeholder="ban@example.com" required autofocus>
              <c:if test="${not empty validationErrors.email}">
                <div class="invalid-feedback"><c:out value="${validationErrors.email}" /></div>
              </c:if>
            </div>

            <div class="mb-4">
              <label for="password" class="form-label">Mật khẩu</label>
              <div class="password-field">
                <input id="password" name="password" type="password"
                       class="form-control form-control-lg ${not empty validationErrors.password ? 'is-invalid' : ''}"
                       autocomplete="current-password" maxlength="128" placeholder="Nhập mật khẩu" required>
                <button class="password-toggle" type="button" data-password-toggle="password"
                        aria-label="Hiện mật khẩu" aria-pressed="false">Hiện</button>
                <c:if test="${not empty validationErrors.password}">
                  <div class="invalid-feedback"><c:out value="${validationErrors.password}" /></div>
                </c:if>
              </div>
            </div>

            <button class="btn btn-brand btn-lg w-100" type="submit">Đăng nhập</button>
          </form>

          <p class="auth-switch mb-0 mt-4">
            Chưa có tài khoản? <a href="${registerUrl}">Đăng ký</a>
          </p>
          <p class="verification-help mb-0 mt-3">
            Chưa nhận được email? <a href="${verificationResendUrl}">Gửi lại email xác minh</a>
          </p>
        </div>
      </div>
    </div>
  </div>
</section>

<%@ include file="../partials/footer.jspf" %>
