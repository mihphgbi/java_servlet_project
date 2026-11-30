<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="registerFormUrl" value="/register" />
<%@ include file="../partials/header.jspf" %>

<section class="auth-section py-5">
  <div class="container py-lg-4">
    <div class="auth-shell registration-shell row g-0 overflow-hidden">
      <div class="col-lg-5 auth-art-panel register-art-panel">
        <div class="auth-art-content">
          <p class="eyebrow mb-2">Join Serein</p>
          <h1>Tạo một góc nhỏ cho bộ sưu tập của bạn.</h1>
          <p>Đăng ký để lưu thông tin cá nhân và sẵn sàng cho những trải nghiệm mua sắm tiếp theo tại Serein.</p>
        </div>
        <div class="auth-media-placeholder" aria-hidden="true"></div>
      </div>

      <div class="col-lg-7 auth-form-panel register-form-panel">
        <div class="auth-form-wrap auth-form-wrap-wide">
          <div class="mb-4">
            <p class="eyebrow mb-2">Tài khoản mới</p>
            <h2>Đăng ký</h2>
            <p class="text-secondary mb-0">Điền thông tin bên dưới để tạo tài khoản Serein.</p>
          </div>

          <c:if test="${not empty registrationError}">
            <div class="alert alert-danger border-0" role="alert"><c:out value="${registrationError}" /></div>
          </c:if>

          <form action="${registerFormUrl}" method="post" accept-charset="UTF-8" novalidate>
            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">

            <div class="mb-3">
              <label for="fullName" class="form-label">Họ và tên</label>
              <input id="fullName" name="fullName" type="text"
                     class="form-control form-control-lg ${not empty validationErrors.fullName ? 'is-invalid' : ''}"
                     value="<c:out value='${fullName}' />" autocomplete="name" maxlength="150"
                     placeholder="Nguyễn An" required autofocus>
              <c:if test="${not empty validationErrors.fullName}">
                <div class="invalid-feedback"><c:out value="${validationErrors.fullName}" /></div>
              </c:if>
            </div>

            <div class="mb-3">
              <label for="email" class="form-label">Email</label>
              <input id="email" name="email" type="email"
                     class="form-control form-control-lg ${not empty validationErrors.email ? 'is-invalid' : ''}"
                     value="<c:out value='${email}' />" autocomplete="email" maxlength="255"
                     placeholder="ban@example.com" required>
              <c:if test="${not empty validationErrors.email}">
                <div class="invalid-feedback"><c:out value="${validationErrors.email}" /></div>
              </c:if>
            </div>

            <div class="mb-3">
              <label for="phone" class="form-label">Số điện thoại <span class="field-optional">Không bắt buộc</span></label>
              <input id="phone" name="phone" type="tel"
                     class="form-control form-control-lg ${not empty validationErrors.phone ? 'is-invalid' : ''}"
                     value="<c:out value='${phone}' />" autocomplete="tel" maxlength="20"
                     placeholder="090 123 4567">
              <c:if test="${not empty validationErrors.phone}">
                <div class="invalid-feedback"><c:out value="${validationErrors.phone}" /></div>
              </c:if>
            </div>

            <div class="mb-3">
              <label for="address" class="form-label">Địa chỉ <span class="field-optional">Không bắt buộc</span></label>
              <textarea id="address" name="address" rows="2"
                        class="form-control ${not empty validationErrors.address ? 'is-invalid' : ''}"
                        autocomplete="street-address" maxlength="500"
                        placeholder="Địa chỉ nhận hàng"><c:out value="${address}" /></textarea>
              <c:if test="${not empty validationErrors.address}">
                <div class="invalid-feedback"><c:out value="${validationErrors.address}" /></div>
              </c:if>
            </div>

            <div class="row g-3 mb-4">
              <div class="col-md-6">
                <label for="password" class="form-label">Mật khẩu</label>
                <div class="password-field">
                  <input id="password" name="password" type="password"
                         class="form-control form-control-lg ${not empty validationErrors.password ? 'is-invalid' : ''}"
                         autocomplete="new-password" maxlength="72" placeholder="Tối thiểu 8 ký tự" required>
                  <button class="password-toggle" type="button" data-password-toggle="password"
                          aria-label="Hiện mật khẩu" aria-pressed="false">Hiện</button>
                  <c:if test="${not empty validationErrors.password}">
                    <div class="invalid-feedback"><c:out value="${validationErrors.password}" /></div>
                  </c:if>
                </div>
              </div>
              <div class="col-md-6">
                <label for="passwordConfirmation" class="form-label">Nhập lại mật khẩu</label>
                <div class="password-field">
                  <input id="passwordConfirmation" name="passwordConfirmation" type="password"
                         class="form-control form-control-lg ${not empty validationErrors.passwordConfirmation ? 'is-invalid' : ''}"
                         autocomplete="new-password" maxlength="72" placeholder="Nhập lại mật khẩu" required>
                  <button class="password-toggle" type="button" data-password-toggle="passwordConfirmation"
                          aria-label="Hiện mật khẩu" aria-pressed="false">Hiện</button>
                  <c:if test="${not empty validationErrors.passwordConfirmation}">
                    <div class="invalid-feedback"><c:out value="${validationErrors.passwordConfirmation}" /></div>
                  </c:if>
                </div>
              </div>
            </div>

            <button class="btn btn-brand btn-lg w-100" type="submit">Tạo tài khoản</button>
          </form>

          <p class="auth-switch mb-0 mt-4">
            Đã có tài khoản? <a href="${loginUrl}">Đăng nhập</a>
          </p>
        </div>
      </div>
    </div>
  </div>
</section>

<%@ include file="../partials/footer.jspf" %>
