<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="formAction" value="${productManagementBase}/${editing ? 'edit' : 'new'}" />
<c:url var="productListUrl" value="${productManagementBase}" />
<%@ include file="../partials/admin-header.jspf" %>

<section class="section-space management-section">
  <div class="container">
    <div class="product-form-shell">
      <div class="d-flex flex-column flex-md-row justify-content-between align-items-md-start gap-3 mb-4">
        <h1 class="mb-0">${editing ? 'Sửa sản phẩm' : 'Thêm sản phẩm'}</h1>
        <a class="btn btn-ghost" href="${productListUrl}">Quay lại danh sách</a>
      </div>

      <c:if test="${empty categories}">
        <div class="alert alert-warning">Cần ít nhất một danh mục ACTIVE trước khi tạo sản phẩm.</div>
      </c:if>

      <form action="${formAction}" method="post" enctype="multipart/form-data" accept-charset="UTF-8" novalidate>
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">
        <c:if test="${editing}"><input type="hidden" name="id" value="<c:out value='${productId}' />"></c:if>

        <div class="row g-4">
          <div class="col-lg-8">
            <div class="form-panel">
              <div class="row g-3">
                <div class="col-md-5">
                  <label class="form-label" for="sku">SKU</label>
                  <input class="form-control ${not empty validationErrors.sku ? 'is-invalid' : ''}"
                         id="sku" name="sku" maxlength="64" value="<c:out value='${sku}' />" required>
                  <c:if test="${not empty validationErrors.sku}"><div class="invalid-feedback"><c:out value="${validationErrors.sku}" /></div></c:if>
                </div>
                <div class="col-md-7">
                  <label class="form-label" for="name">Tên sản phẩm</label>
                  <input class="form-control ${not empty validationErrors.name ? 'is-invalid' : ''}"
                         id="name" name="name" maxlength="200" value="<c:out value='${name}' />" required>
                  <c:if test="${not empty validationErrors.name}"><div class="invalid-feedback"><c:out value="${validationErrors.name}" /></div></c:if>
                </div>
                <div class="col-12">
                  <label class="form-label" for="description">Mô tả <span class="field-optional">Không bắt buộc</span></label>
                  <textarea class="form-control ${not empty validationErrors.description ? 'is-invalid' : ''}"
                            id="description" name="description" rows="5" maxlength="10000"><c:out value="${description}" /></textarea>
                  <c:if test="${not empty validationErrors.description}"><div class="invalid-feedback"><c:out value="${validationErrors.description}" /></div></c:if>
                </div>
                <div class="col-md-6">
                  <label class="form-label" for="price">Giá bán (VND)</label>
                  <input class="form-control ${not empty validationErrors.price ? 'is-invalid' : ''}"
                         id="price" name="price" type="number" min="0" step="0.01" value="<c:out value='${price}' />" required>
                  <c:if test="${not empty validationErrors.price}"><div class="invalid-feedback"><c:out value="${validationErrors.price}" /></div></c:if>
                </div>
                <div class="col-md-6">
                  <label class="form-label" for="stockQuantity">Tồn kho</label>
                  <input class="form-control ${not empty validationErrors.stockQuantity ? 'is-invalid' : ''}"
                         id="stockQuantity" name="stockQuantity" type="number" min="0" step="1" value="<c:out value='${stockQuantity}' />" required>
                  <c:if test="${not empty validationErrors.stockQuantity}"><div class="invalid-feedback"><c:out value="${validationErrors.stockQuantity}" /></div></c:if>
                </div>
                <div class="col-12">
                  <div class="product-image-uploader ${not empty validationErrors.image ? 'is-invalid' : ''}"
                       data-product-image-uploader data-max-image-size-mb="${maxImageSizeMb}">
                    <div class="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-2">
                      <div>
                        <label class="form-label mb-1" for="image">Ảnh sản phẩm <span class="field-optional">Không bắt buộc</span></label>
                        <p class="form-text mt-0 mb-0">Chọn 1 ảnh JPEG, PNG hoặc WebP, tối đa ${maxImageSizeMb} MB. Ảnh tải lên sẽ là ảnh bìa và thay thế ảnh hiện tại.</p>
                      </div>
                    </div>

                    <c:if test="${not empty currentImageUrl}">
                      <c:url var="currentImagePreviewUrl" value="${currentImageUrl}" />
                      <div class="product-image-preview mb-3" data-existing-image-preview>
                        <div class="product-image-preview-card" data-existing-image>
                          <img src="${currentImagePreviewUrl}" alt="<c:out value='${name}' />">
                          <span class="product-image-caption">Ảnh hiện tại</span>
                          <label class="product-image-remove-choice">
                            <input type="checkbox" name="removeImage" value="true" data-remove-existing-image ${removeImage ? 'checked' : ''}>
                            <span>Xóa ảnh</span>
                          </label>
                        </div>
                      </div>
                    </c:if>

                    <input class="form-control" id="image" name="image" type="file"
                           accept="image/jpeg,image/png,image/webp" data-product-image-input>
                    <div class="product-image-preview mt-3" data-new-image-preview></div>
                    <p class="text-danger small mt-2 mb-0" data-product-image-client-error hidden></p>
                  </div>
                  <c:if test="${not empty validationErrors.image}">
                    <div class="invalid-feedback d-block"><c:out value="${validationErrors.image}" /></div>
                  </c:if>
                </div>
              </div>
            </div>
          </div>

          <div class="col-lg-4">
            <div class="form-panel h-100">
              <div class="mb-3">
                <label class="form-label" for="categoryId">Danh mục</label>
                <select class="form-select ${not empty validationErrors.categoryId ? 'is-invalid' : ''}"
                        id="categoryId" name="categoryId" required>
                  <option value="">Chọn danh mục</option>
                  <c:forEach var="category" items="${categories}">
                    <option value="${category.id}" ${selectedCategoryId == category.id ? 'selected' : ''}><c:out value="${category.name}" /></option>
                  </c:forEach>
                </select>
                <c:if test="${not empty validationErrors.categoryId}"><div class="invalid-feedback"><c:out value="${validationErrors.categoryId}" /></div></c:if>
              </div>
              <div class="mb-3">
                <label class="form-label" for="status">Trạng thái</label>
                <select class="form-select ${not empty validationErrors.status ? 'is-invalid' : ''}"
                        id="status" name="status" required>
                  <c:forEach var="statusOption" items="${statusOptions}">
                    <option value="${statusOption.name()}" ${selectedStatus == statusOption.name() ? 'selected' : ''}>
                      <c:choose>
                        <c:when test="${statusOption == 'ACTIVE'}">Đang bán</c:when>
                        <c:when test="${statusOption == 'INACTIVE'}">Ngừng bán</c:when>
                        <c:otherwise>Bản nháp</c:otherwise>
                      </c:choose>
                    </option>
                  </c:forEach>
                </select>
                <c:if test="${not empty validationErrors.status}"><div class="invalid-feedback"><c:out value="${validationErrors.status}" /></div></c:if>
              </div>
              <div class="form-check featured-check">
                <input class="form-check-input" id="featured" name="featured" type="checkbox" ${featured ? 'checked' : ''}>
                <label class="form-check-label" for="featured">
                  Sản phẩm tiêu biểu
                </label>
              </div>
              <button class="btn btn-brand w-100 mt-4" type="submit" ${empty categories ? 'disabled' : ''}>
                ${editing ? 'Lưu thay đổi' : 'Tạo sản phẩm'}
              </button>
            </div>
          </div>
        </div>
      </form>
    </div>
  </div>
</section>

<%@ include file="../partials/admin-footer.jspf" %>
