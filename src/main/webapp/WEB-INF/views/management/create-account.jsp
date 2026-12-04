<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ include file="../partials/admin-header.jspf" %>
<c:url var="accountCreationUrl" value="${accountCreationPath}" />

<div class="container">
  <div class="admin-account-form">
    <div class="admin-page-header mb-3">
      <h1 class="admin-page-title mb-0">${editing ? 'Sửa tài khoản' : 'Tạo tài khoản'}</h1>
      <a class="btn btn-outline-secondary" href="${adminAccountsUrl}">Về danh sách</a>
    </div>

    <form class="admin-form-panel" action="${accountCreationUrl}" method="post" accept-charset="UTF-8" novalidate>
      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">
      <c:if test="${editing}">
        <input type="hidden" name="id" value="<c:out value='${accountId}' />">
      </c:if>
      <c:if test="${not empty validationErrors.account}">
        <div class="alert alert-danger" role="alert"><c:out value="${validationErrors.account}" /></div>
      </c:if>

      <c:if test="${not empty accountCreationError}">
        <div class="alert alert-danger" role="alert"><c:out value="${accountCreationError}" /></div>
      </c:if>

      <div class="row g-3">
        <div class="col-sm-6">
          <label for="fullName" class="form-label">Họ và tên</label>
          <input id="fullName" name="fullName" type="text"
                 class="form-control ${not empty validationErrors.fullName ? 'is-invalid' : ''}"
                 value="<c:out value='${fullName}' />" autocomplete="name" maxlength="150"
                 aria-describedby="full-name-error" aria-invalid="${not empty validationErrors.fullName}" required>
          <div class="invalid-feedback" id="full-name-error"><c:out value="${validationErrors.fullName}" /></div>
        </div>

        <div class="col-sm-6">
          <label for="role" class="form-label">Vai trò</label>
          <select id="role" name="role"
                  class="form-select ${not empty validationErrors.role ? 'is-invalid' : ''}"
                  aria-describedby="role-error" aria-invalid="${not empty validationErrors.role}" required>
            <option value="">Chọn vai trò</option>
            <c:forEach var="roleOption" items="${creatableRoles}">
              <option value="${roleOption.name()}" ${selectedRole == roleOption.name() ? 'selected' : ''}>
                <c:choose>
                  <c:when test="${roleOption == 'ADMIN'}">Quản trị viên</c:when>
                  <c:when test="${roleOption == 'AGENT'}">Agent</c:when>
                  <c:otherwise>Khách hàng</c:otherwise>
                </c:choose>
              </option>
            </c:forEach>
          </select>
          <div class="invalid-feedback" id="role-error"><c:out value="${validationErrors.role}" /></div>
        </div>

        <div class="col-sm-6">
          <label for="email" class="form-label">Email</label>
          <input id="email" name="email" type="email"
                 class="form-control ${not empty validationErrors.email ? 'is-invalid' : ''}"
                 value="<c:out value='${email}' />" autocomplete="email" maxlength="255"
                 aria-describedby="email-error" aria-invalid="${not empty validationErrors.email}" required>
          <div class="invalid-feedback" id="email-error"><c:out value="${validationErrors.email}" /></div>
        </div>

        <div class="col-sm-6">
          <label for="phone" class="form-label">Số điện thoại <span class="field-optional">Không bắt buộc</span></label>
          <input id="phone" name="phone" type="tel"
                 class="form-control ${not empty validationErrors.phone ? 'is-invalid' : ''}"
                 value="<c:out value='${phone}' />" autocomplete="tel" maxlength="20"
                 aria-describedby="phone-error" aria-invalid="${not empty validationErrors.phone}">
          <div class="invalid-feedback" id="phone-error"><c:out value="${validationErrors.phone}" /></div>
        </div>

        <div class="col-12">
          <label for="address" class="form-label">Địa chỉ <span class="field-optional">Không bắt buộc</span></label>
          <input id="address" name="address" type="text"
                 class="form-control ${not empty validationErrors.address ? 'is-invalid' : ''}"
                 value="<c:out value='${address}' />" autocomplete="street-address" maxlength="500"
                 aria-describedby="address-error" aria-invalid="${not empty validationErrors.address}">
          <div class="invalid-feedback" id="address-error"><c:out value="${validationErrors.address}" /></div>
        </div>

        <c:if test="${editing}">
          <div class="col-sm-6">
            <label for="status" class="form-label">Trạng thái</label>
            <select id="status" name="status" required
                    class="form-select ${not empty validationErrors.status ? 'is-invalid' : ''}"
                    aria-describedby="status-error" aria-invalid="${not empty validationErrors.status}">
              <c:forEach var="statusOption" items="${statusOptions}">
                <option value="${statusOption}" ${selectedStatus == statusOption.name() ? 'selected' : ''}>
                  <c:choose>
                    <c:when test="${statusOption == 'ACTIVE'}">Hoạt động</c:when>
                    <c:when test="${statusOption == 'LOCKED'}">Đã khóa</c:when>
                    <c:otherwise>Ngừng hoạt động</c:otherwise>
                  </c:choose>
                </option>
              </c:forEach>
            </select>
            <div class="invalid-feedback" id="status-error"><c:out value="${validationErrors.status}" /></div>
          </div>
        </c:if>
        <c:if test="${not editing}">
        <div class="col-sm-6">
          <label for="password" class="form-label">Mật khẩu</label>
          <input id="password" name="password" type="password"
                 class="form-control ${not empty validationErrors.password ? 'is-invalid' : ''}"
                 autocomplete="new-password" maxlength="72"
                 aria-describedby="password-error" aria-invalid="${not empty validationErrors.password}" required>
          <div class="invalid-feedback" id="password-error"><c:out value="${validationErrors.password}" /></div>
        </div>

        <div class="col-sm-6">
          <label for="passwordConfirmation" class="form-label">Nhập lại mật khẩu</label>
          <input id="passwordConfirmation" name="passwordConfirmation" type="password"
                 class="form-control ${not empty validationErrors.passwordConfirmation ? 'is-invalid' : ''}"
                 autocomplete="new-password" maxlength="72"
                 aria-describedby="password-confirmation-error"
                 aria-invalid="${not empty validationErrors.passwordConfirmation}" required>
          <div class="invalid-feedback" id="password-confirmation-error">
            <c:out value="${validationErrors.passwordConfirmation}" />
          </div>
        </div>
        </c:if>
      </div>

      <button class="btn btn-brand mt-4" type="submit">${editing ? 'Lưu thay đổi' : 'Tạo tài khoản'}</button>
    </form>
  </div>
</div>

<%@ include file="../partials/admin-footer.jspf" %>
