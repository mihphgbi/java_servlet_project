<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:url var="cartItemsUrl" value="/cart/items" />
<c:url var="productsPageUrl" value="/products" />
<%@ include file="../partials/customer-header.jspf" %>

<section class="section-space cart-section">
  <div class="container">
    <div class="cart-heading mb-4">
      <p class="eyebrow mb-2">Your selection</p>
      <h1>Giỏ hàng</h1>
      <p class="mb-0">Kiểm tra những món bạn đã chọn trước khi chuyển sang bước đặt hàng.</p>
    </div>

    <c:choose>
      <c:when test="${not empty cartSummary.lines}">
        <div class="row g-4 align-items-start">
          <div class="col-lg-8">
            <div class="cart-lines">
              <c:forEach var="line" items="${cartSummary.lines}">
                <article class="cart-line">
                  <div class="cart-line-media">
                    <c:choose>
                      <c:when test="${not empty line.product.imageUrl}">
                        <c:url var="cartProductImageUrl" value="${line.product.imageUrl}" />
                        <img src="${cartProductImageUrl}" alt="<c:out value='${line.product.name}' />">
                      </c:when>
                      <c:otherwise><div class="product-image-placeholder" aria-label="Chưa có ảnh"></div></c:otherwise>
                    </c:choose>
                  </div>
                  <div class="cart-line-copy">
                    <span class="management-meta"><c:out value="${line.product.categoryName}" /> · <c:out value="${line.product.sku}" /></span>
                    <h2><c:out value="${line.product.name}" /></h2>
                    <strong><fmt:formatNumber value="${line.product.price}" type="number" groupingUsed="true" maxFractionDigits="0" />₫</strong>
                  </div>
                  <form class="cart-quantity-form" action="${cartItemsUrl}" method="post" accept-charset="UTF-8">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">
                    <input type="hidden" name="action" value="update">
                    <input type="hidden" name="productId" value="<c:out value='${line.product.id}' />">
                    <input type="hidden" name="returnTo" value="/cart">
                    <label class="visually-hidden" for="quantity-${line.product.id}">Số lượng <c:out value="${line.product.name}" /></label>
                    <input class="form-control" id="quantity-${line.product.id}" name="quantity" type="number"
                           min="1" max="${line.product.stockQuantity}" value="${line.quantity}">
                    <button class="btn btn-sm btn-outline-secondary" type="submit">Cập nhật</button>
                  </form>
                  <div class="cart-line-total">
                    <strong><fmt:formatNumber value="${line.lineTotal}" type="number" groupingUsed="true" maxFractionDigits="0" />₫</strong>
                    <form action="${cartItemsUrl}" method="post" accept-charset="UTF-8">
                      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">
                      <input type="hidden" name="action" value="remove">
                      <input type="hidden" name="productId" value="<c:out value='${line.product.id}' />">
                      <input type="hidden" name="returnTo" value="/cart">
                      <button class="btn btn-link btn-sm text-danger p-0" type="submit">Bỏ khỏi giỏ</button>
                    </form>
                  </div>
                </article>
              </c:forEach>
            </div>
          </div>
          <div class="col-lg-4">
            <aside class="cart-summary-card">
              <p class="eyebrow mb-2">Tạm tính</p>
              <div class="d-flex justify-content-between gap-3 mb-2"><span>Số lượng</span><strong><c:out value="${cartSummary.totalQuantity}" /></strong></div>
              <div class="cart-summary-total d-flex justify-content-between gap-3"><span>Tổng cộng</span><strong><fmt:formatNumber value="${cartSummary.subtotal}" type="number" groupingUsed="true" maxFractionDigits="0" />₫</strong></div>
              <p class="cart-note">Phí vận chuyển và thông tin nhận hàng sẽ được xử lý ở bước checkout tiếp theo.</p>
              <button class="btn btn-brand w-100" type="button" disabled>Checkout sắp ra mắt</button>
            </aside>
          </div>
        </div>
      </c:when>
      <c:otherwise>
        <div class="empty-state text-center p-5">
          <span class="empty-mark" aria-hidden="true">S</span>
          <h2>Giỏ hàng đang trống</h2>
          <p>Chọn một món từ catalog để bắt đầu.</p>
          <a class="btn btn-brand" href="${productsPageUrl}">Xem sản phẩm</a>
        </div>
      </c:otherwise>
    </c:choose>
  </div>
</section>

<%@ include file="../partials/customer-footer.jspf" %>
