<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="partials/customer-header.jspf" %>

<section class="hero-section section-hero-background">
  <div class="container py-5 py-lg-6">
    <div class="row align-items-center g-5">
      <div class="col-lg-6">
        <p class="eyebrow mb-3">Serein / Fandom goods store</p>
        <h1 class="hero-title">Mang thế giới bạn yêu <span>về gần hơn.</span></h1>
        <p class="hero-copy mt-4 mb-0">
          Serein tuyển chọn doll, figure và goods từ phim hoạt hình, tiểu thuyết, game —
          đồng thời nhận order artbook, standee và những món khó tìm theo yêu cầu.
        </p>
        <div class="hero-actions d-flex flex-wrap gap-3 mt-4 pt-2">
          <a class="btn btn-brand btn-lg" href="${productsUrl}">Xem sản phẩm</a>
          <a class="btn btn-outline-store btn-lg" href="#order">Gửi yêu cầu order</a>
        </div>
        <div class="hero-meta mt-5" aria-label="Nhóm sản phẩm">
          <span>Animation</span><span>Novel</span><span>Game</span><span>Limited goods</span>
        </div>
      </div>
      <div class="col-lg-6">
        <div class="hero-visual">
          <div class="selection-heading">
            <span class="visual-label">Serein selection</span>
            <span class="selection-caption">Curated fandom goods</span>
          </div>
          <div class="hero-media-placeholder">
            <img class="hero-banner-image" src="${heroBannerUrl}" width="483" height="340"
                 alt="Serein Goods Shop với standee, figure và acrylic goods" fetchpriority="high">
          </div>
        </div>
      </div>
    </div>
  </div>
</section>

<section id="collections" class="section-space collections-section">
  <div class="container">
    <div class="section-heading row align-items-end g-3 mb-4 mb-lg-5">
      <div class="col-lg-7">
        <p class="eyebrow mb-2">Shop by collection</p>
        <h2>Mỗi fandom, một góc để nhớ.</h2>
      </div>
      <div class="col-lg-5"><p class="section-intro mb-0">Từ món nhỏ mang theo mỗi ngày đến artbook dành riêng cho kệ sưu tầm.</p></div>
    </div>
    <div class="collection-grid">
      <a class="collection-card collection-toys" href="${productsUrl}">
        <div><span class="collection-kicker">Soft & collectible</span><h3>Doll & figure</h3><p>Plush doll, chibi figure và các món trang trí lấy cảm hứng từ nhân vật bạn yêu thích.</p><span class="collection-link">Xem sản phẩm</span></div>
        <div class="collection-media-placeholder" aria-hidden="true"></div>
      </a>
      <a class="collection-card collection-accessories" href="${productsUrl}">
        <div><span class="collection-kicker">Carry your fandom</span><h3>Fandom goods</h3><p>Badge, keychain, card và acrylic goods để mang câu chuyện yêu thích đi cùng bạn.</p><span class="collection-link">Xem sản phẩm</span></div>
        <div class="collection-media-placeholder" aria-hidden="true"></div>
      </a>
      <a class="collection-card collection-goods" href="${productsUrl}">
        <div><span class="collection-kicker">For your shelf</span><h3>Artbook & standee</h3><p>Ấn phẩm, tranh minh họa và standee dành cho góc sưu tầm có câu chuyện riêng.</p><span class="collection-link">Xem sản phẩm</span></div>
        <div class="collection-media-placeholder" aria-hidden="true"></div>
      </a>
    </div>
  </div>
</section>

<section id="featured" class="section-space featured-section">
  <div class="container">
    <div class="section-heading d-flex flex-column flex-sm-row justify-content-between align-items-sm-end gap-3 mb-4">
      <div><p class="eyebrow mb-2">New in store</p><h2>Mới về tại Serein</h2></div>
      <a class="text-link" href="${productsUrl}">Xem tất cả sản phẩm</a>
    </div>
    <c:if test="${databaseUnavailable}">
      <div class="alert store-alert" role="alert"><strong>Gian hàng tạm thời gián đoạn.</strong> Vui lòng thử lại sau.</div>
    </c:if>
    <c:choose>
      <c:when test="${not empty products}">
        <div class="product-carousel" data-product-carousel>
          <div class="product-carousel-controls" aria-label="Điều khiển carousel sản phẩm">
            <button class="carousel-arrow" type="button" data-carousel-previous aria-label="Sản phẩm trước">←</button>
            <button class="carousel-arrow" type="button" data-carousel-next aria-label="Sản phẩm tiếp theo">→</button>
          </div>
          <div class="product-carousel-track" data-carousel-track tabindex="0">
            <c:forEach var="product" items="${products}">
              <div class="product-carousel-item"><%@ include file="partials/product-card.jspf" %></div>
            </c:forEach>
          </div>
        </div>
      </c:when>
      <c:otherwise>
        <div class="empty-state text-center p-5"><span class="empty-mark" aria-hidden="true">S</span><h3>Gian hàng đang cập nhật</h3><p class="mb-0">Những món mới sẽ sớm xuất hiện tại đây.</p></div>
      </c:otherwise>
    </c:choose>
  </div>
</section>

<section id="order" class="section-space order-section">
  <div class="container">
    <div class="order-panel">
      <div class="row g-0">
        <div class="col-lg-5 order-intro p-4 p-md-5">
          <p class="eyebrow mb-3">Serein order desk</p>
          <h2>Tìm món khó,<br>để Serein cùng bạn order.</h2>
          <p class="mt-3 mb-0">Gửi link hoặc hình ảnh sản phẩm. Shop tiếp nhận yêu cầu order goods, artbook, standee và vật phẩm giới hạn phù hợp với nhu cầu sưu tầm.</p>
        </div>
        <div class="col-lg-7 order-details p-4 p-md-5">
          <div class="order-item"><span>Gửi sản phẩm</span><p>Cho shop biết link, hình ảnh, phiên bản và số lượng bạn đang tìm.</p></div>
          <div class="order-item"><span>Xác nhận thông tin</span><p>Hai bên thống nhất sản phẩm và các thông tin cần thiết trước khi đặt.</p></div>
          <div class="order-item"><span>Theo dõi đơn</span><p>Trạng thái order được cập nhật trong suốt quá trình xử lý.</p></div>
          <a class="btn btn-dark mt-3" href="${loginUrl}">Đăng nhập để bắt đầu</a>
        </div>
      </div>
    </div>
  </div>
</section>

<section id="about" class="section-space about-section">
  <div class="container">
    <div class="about-strip row g-0 align-items-stretch">
      <div class="col-lg-4 about-title"><p class="eyebrow mb-3">About Serein</p><h2>Một nơi dành cho người sưu tầm.</h2></div>
      <div class="col-lg-8 about-copy"><p>Serein không giới hạn trong một thể loại. Shop tìm kiếm những món đồ giúp bạn lưu lại một nhân vật, một khung cảnh hay một câu chuyện từng khiến mình rung động — từ animation và tiểu thuyết đến thế giới game.</p><p class="mb-0">Danh mục được xây dựng quanh doll, toys, fandom goods và các đơn order theo nhu cầu thực tế.</p></div>
    </div>
  </div>
</section>

<section class="section-space account-cta-section">
  <div class="container">
    <div class="account-cta px-4 py-5 text-center">
      <c:choose>
        <c:when test="${not empty sessionScope.authenticatedUser}"><p class="eyebrow justify-content-center mb-2">Tài khoản Serein</p><h2>Chào <c:out value="${sessionScope.authenticatedUser.fullName}" />.</h2><p>Xem lại thông tin tài khoản của bạn.</p><a class="btn btn-dark" href="${accountUrl}">Xem tài khoản</a></c:when>
        <c:otherwise><p class="eyebrow justify-content-center mb-2">Stay connected</p><h2>Giữ những món bạn yêu trong tầm mắt.</h2><a class="btn btn-dark mt-4" href="${loginUrl}">Đăng nhập</a></c:otherwise>
      </c:choose>
    </div>
  </div>
</section>

<%@ include file="partials/customer-footer.jspf" %>
