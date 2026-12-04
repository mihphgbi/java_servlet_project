<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ include file="../partials/admin-header.jspf" %>
<c:url var="categoryFormUrl" value="${categoryFormPath}" />

<div class="container">
  <h1 class="admin-page-title"><c:out value="${pageTitle}" /></h1>

  <c:if test="${not empty categoryError}">
    <div class="alert alert-danger" role="alert"><c:out value="${categoryError}" /></div>
  </c:if>

  <form class="admin-form-panel admin-account-form" action="${categoryFormUrl}" method="post" accept-charset="UTF-8">
    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">
    <c:if test="${not empty categoryId}">
      <input type="hidden" name="id" value="<c:out value='${categoryId}' />">
    </c:if>

    <div class="mb-3">
      <label class="form-label" for="categoryName">Tên danh mục</label>
      <input class="form-control ${not empty validationErrors.name ? 'is-invalid' : ''}"
             type="text" id="categoryName" name="name" required maxlength="120"
             value="<c:out value='${categoryName}' />"
             aria-invalid="${not empty validationErrors.name}" aria-describedby="categoryNameError">
      <div class="invalid-feedback" id="categoryNameError"><c:out value="${validationErrors.name}" /></div>
    </div>
    <div class="mb-3">
      <label class="form-label" for="categorySlug">Slug</label>
      <input class="form-control ${not empty validationErrors.slug ? 'is-invalid' : ''}"
             type="text" id="categorySlug" name="slug" required maxlength="140"
             value="<c:out value='${categorySlug}' />"
             aria-invalid="${not empty validationErrors.slug}" aria-describedby="categorySlugHelp categorySlugError">
      <div class="form-text" id="categorySlugHelp">Dùng chữ thường, số và dấu gạch ngang, ví dụ do-choi.</div>
      <div class="invalid-feedback" id="categorySlugError"><c:out value="${validationErrors.slug}" /></div>
    </div>
    <div class="mb-3">
      <label class="form-label" for="categoryDescription">Mô tả</label>
      <textarea class="form-control ${not empty validationErrors.description ? 'is-invalid' : ''}"
                id="categoryDescription" name="description" rows="3" maxlength="500"
                aria-invalid="${not empty validationErrors.description}"
                aria-describedby="categoryDescriptionError"><c:out value="${categoryDescription}" /></textarea>
      <div class="invalid-feedback" id="categoryDescriptionError"><c:out value="${validationErrors.description}" /></div>
    </div>
    <div class="mb-4">
      <label class="form-label" for="categoryStatus">Trạng thái</label>
      <select class="form-select ${not empty validationErrors.status ? 'is-invalid' : ''}"
              id="categoryStatus" name="status" required aria-invalid="${not empty validationErrors.status}"
              aria-describedby="categoryStatusHelp categoryStatusError">
        <option value="">Chọn trạng thái</option>
        <option value="ACTIVE" ${categoryStatus == 'ACTIVE' ? 'selected' : ''}>Hoạt động</option>
        <option value="INACTIVE" ${categoryStatus == 'INACTIVE' ? 'selected' : ''}>Ngừng hoạt động</option>
      </select>
      <div class="form-text" id="categoryStatusHelp">Danh mục ngừng hoạt động sẽ ẩn sản phẩm liên quan khỏi cửa hàng.</div>
      <div class="invalid-feedback" id="categoryStatusError"><c:out value="${validationErrors.status}" /></div>
    </div>
    <div class="d-flex flex-wrap gap-2">
      <button class="btn btn-brand" type="submit">Lưu danh mục</button>
      <a class="btn btn-outline-secondary" href="${adminCategoriesUrl}">Hủy</a>
    </div>
  </form>
</div>

<%@ include file="../partials/admin-footer.jspf" %>
