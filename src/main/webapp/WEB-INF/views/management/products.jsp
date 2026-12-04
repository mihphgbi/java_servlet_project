<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:url var="newProductUrl" value="${productManagementBase}/new" />
<%@ include file="../partials/admin-header.jspf" %>

<section class="section-space management-section">
  <div class="container">
    <div class="management-heading d-flex flex-column flex-md-row justify-content-between align-items-md-end gap-3 mb-4">
      <h1 class="mb-0">Quản lý sản phẩm</h1>
      <a class="btn btn-brand" href="${newProductUrl}">Thêm sản phẩm</a>
    </div>

    <c:choose>
      <c:when test="${not empty products}">
        <div class="management-table-wrap table-responsive">
          <table class="table align-middle mb-0 management-table">
            <thead>
            <tr>
              <th>Sản phẩm</th>
              <th>Danh mục</th>
              <th>Giá / tồn</th>
              <th>Người tạo</th>
              <th>Trạng thái</th>
              <c:if test="${isAdmin}">
                <th class="text-center" title="Nhật ký">
                  <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true" focusable="false">
                    <path d="M7 3h7l4 4v14H7zM14 3v5h4M10 12h5M10 16h5"
                          fill="none" stroke="currentColor" stroke-width="1.8"
                          stroke-linecap="round" stroke-linejoin="round" />
                  </svg>
                  <span class="visually-hidden">Nhật ký</span>
                </th>
              </c:if>
              <th class="text-end">Thao tác</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="product" items="${products}">
              <%@ include file="../partials/product-management-row.jspf" %>
            </c:forEach>
            </tbody>
          </table>
        </div>

        <c:if test="${isAdmin}">
          <c:forEach var="product" items="${products}">
            <c:set var="productAuditLogs" value="${productAuditLogsByProduct[product.id]}" />
            <div class="modal fade" id="product-audit-${product.id}" tabindex="-1"
                 aria-labelledby="product-audit-title-${product.id}" aria-hidden="true">
              <div class="modal-dialog modal-lg modal-dialog-scrollable modal-dialog-centered">
                <div class="modal-content">
                  <div class="modal-header">
                    <div>
                      <h2 class="modal-title fs-5" id="product-audit-title-${product.id}">Nhật ký chỉnh sửa</h2>
                      <span class="management-meta">
                        <c:out value="${product.name}" /> · <c:out value="${product.sku}" />
                      </span>
                    </div>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button>
                  </div>
                  <div class="modal-body p-0">
                    <c:choose>
                      <c:when test="${not empty productAuditLogs}">
                        <div class="table-responsive">
                          <table class="table align-middle mb-0 management-table">
                            <thead>
                            <tr>
                              <th>Thao tác</th>
                              <th>Người thực hiện</th>
                              <th>Thời gian</th>
                            </tr>
                            </thead>
                            <tbody>
                            <c:forEach var="auditLog" items="${productAuditLogs}">
                              <tr>
                                <td>
                                  <c:choose>
                                    <c:when test="${auditLog.action == 'CREATE'}">Tạo sản phẩm</c:when>
                                    <c:when test="${auditLog.action == 'ARCHIVE'}">Ngừng bán</c:when>
                                    <c:when test="${auditLog.action == 'DELETE'}">Xóa sản phẩm</c:when>
                                    <c:otherwise>Cập nhật</c:otherwise>
                                  </c:choose>
                                </td>
                                <td>
                                  <c:out value="${auditLog.changedByName}" />
                                  <c:if test="${not empty auditLog.changedBy}">
                                    <span class="management-meta d-block">ID: <c:out value="${auditLog.changedBy}" /></span>
                                  </c:if>
                                </td>
                                <td>
                                  <fmt:formatDate value="${auditLog.changedAtDate}"
                                                  pattern="dd/MM/yyyy HH:mm"
                                                  timeZone="Asia/Ho_Chi_Minh" />
                                </td>
                              </tr>
                            </c:forEach>
                            </tbody>
                          </table>
                        </div>
                      </c:when>
                      <c:otherwise>
                        <div class="empty-state text-center p-5">
                          <h3 class="h5 mb-0">Chưa có nhật ký</h3>
                        </div>
                      </c:otherwise>
                    </c:choose>
                  </div>
                  <div class="modal-footer">
                    <button type="button" class="btn btn-ghost" data-bs-dismiss="modal">Đóng</button>
                  </div>
                </div>
              </div>
            </div>
          </c:forEach>
        </c:if>
      </c:when>
      <c:otherwise>
        <div class="empty-state text-center p-5">
          <h2>Chưa có sản phẩm</h2>
          <p>Thêm sản phẩm đầu tiên để bắt đầu xây dựng catalog.</p>
          <a class="btn btn-brand" href="${newProductUrl}">Thêm sản phẩm</a>
        </div>
      </c:otherwise>
    </c:choose>

  </div>
</section>

<%@ include file="../partials/admin-footer.jspf" %>
