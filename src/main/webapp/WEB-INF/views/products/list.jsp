<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="../partials/customer-header.jspf" %>

<section class="catalog-hero">
  <div class="container catalog-hero-container">
    <div class="row align-items-center g-4 g-lg-5">
      <div class="col-lg-7">
        <p class="eyebrow mb-2">Serein catalogue</p>
        <h1>Goods cho những thế giới bạn yêu.</h1>
      </div>
      <div class="col-lg-5">
        <div class="catalog-hero-aside">
          <span class="catalog-hero-label">Curated at Serein</span>
          <p class="catalog-intro mb-0">Doll, figure, artbook, standee và fandom goods đang có tại shop.</p>
        </div>
      </div>
    </div>
  </div>
</section>

<section class="container section-space pt-5">
  <div class="catalog-toolbar d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
    <div>
      <p class="eyebrow mb-1">Tất cả sản phẩm</p>
      <h2 class="h4 mb-0">Món mới nhất</h2>
    </div>
    <div class="catalog-chips" aria-label="Nhóm sản phẩm hiện có">
      <span>Doll & figure</span><span>Fandom goods</span><span>Artbook & standee</span>
    </div>
  </div>

  <c:if test="${databaseUnavailable}">
    <div class="alert store-alert" role="alert">
      <strong>Gian hàng tạm thời gián đoạn.</strong> Vui lòng thử lại sau.
    </div>
  </c:if>

  <c:choose>
    <c:when test="${not empty products}">
      <div class="row row-cols-1 row-cols-sm-2 row-cols-lg-3 row-cols-xl-4 g-4">
        <c:forEach var="product" items="${products}">
          <%@ include file="../partials/product-card.jspf" %>
        </c:forEach>
      </div>
    </c:when>
    <c:otherwise>
      <div class="empty-state text-center p-5">
        <span class="empty-mark" aria-hidden="true">S</span>
        <h2>Chưa có món nào lên kệ</h2>
        <p class="mb-0">Serein đang chuẩn bị những món mới cho kệ hàng.</p>
      </div>
    </c:otherwise>
  </c:choose>
</section>

<%@ include file="../partials/customer-footer.jspf" %>
