<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ include file="../partials/admin-header.jspf" %>
<c:url var="createCategoryUrl" value="/admin/categories/create" />
<c:url var="deleteCategoryUrl" value="/admin/categories/delete" />

<div class="container">
  <div class="admin-page-header mb-4">
    <h1 class="admin-page-title mb-0">Quản lý danh mục</h1>
    <c:if test="${canEditCategories}">
      <a class="btn btn-brand" href="${createCategoryUrl}">Thêm danh mục</a>
    </c:if>
  </div>

  <c:choose>
    <c:when test="${not empty categoryError}">
      <div class="alert alert-danger" role="alert"><c:out value="${categoryError}" /></div>
    </c:when>
    <c:when test="${empty categories}">
      <p class="admin-form-panel mb-0">Không có danh mục trên trang này.</p>
    </c:when>
    <c:otherwise>
      <div class="management-table-wrap table-responsive">
        <table class="table management-table admin-accounts-table align-middle mb-0" aria-label="Danh sách danh mục">
          <thead>
          <tr>
            <th scope="col">Danh mục</th>
            <th scope="col">Trạng thái</th>
            <c:if test="${canEditCategories}"><th scope="col" class="text-end">Thao tác</th></c:if>
          </tr>
          </thead>
          <tbody>
          <c:forEach var="category" items="${categories}">
            <tr>
              <td class="admin-account-identity">
                <strong class="d-block"><c:out value="${category.name}" /></strong>
                <span class="management-meta"><c:out value="${category.slug}" /></span>
                <c:if test="${not empty category.description}">
                  <div><c:out value="${category.description}" /></div>
                </c:if>
              </td>
              <td>${category.status == 'ACTIVE' ? 'Hoạt động' : 'Ngừng hoạt động'}</td>
              <c:if test="${canEditCategories}">
                <c:url var="editCategoryUrl" value="/admin/categories/edit">
                  <c:param name="id" value="${category.id}" />
                </c:url>
                <td>
                  <div class="d-flex flex-wrap justify-content-end gap-2">
                    <a class="btn btn-sm btn-outline-secondary" href="${editCategoryUrl}">Sửa</a>
                    <form action="${deleteCategoryUrl}" method="post" accept-charset="UTF-8">
                      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">
                      <input type="hidden" name="id" value="<c:out value='${category.id}' />">
                      <button class="btn btn-sm btn-outline-danger" type="submit"
                              data-confirm="Xóa danh mục và ẩn các sản phẩm thuộc danh mục này khỏi cửa hàng?">Xóa</button>
                    </form>
                  </div>
                </td>
              </c:if>
            </tr>
          </c:forEach>
          </tbody>
        </table>
      </div>
    </c:otherwise>
  </c:choose>

  <c:if test="${pageNumber > 1 or hasNextPage}">
    <c:if test="${pageNumber > 1}">
      <c:url var="previousPageUrl" value="/admin/categories">
        <c:param name="page" value="${pageNumber - 1}" />
        <c:param name="size" value="${pageSize}" />
      </c:url>
      <c:if test="${pageNumber > 2}">
        <c:url var="firstPageUrl" value="/admin/categories">
          <c:param name="size" value="${pageSize}" />
        </c:url>
      </c:if>
    </c:if>
    <c:if test="${hasNextPage}">
      <c:url var="nextPageUrl" value="/admin/categories">
        <c:param name="page" value="${pageNumber + 1}" />
        <c:param name="size" value="${pageSize}" />
      </c:url>
    </c:if>
    <%@ include file="../partials/admin-pagination.jspf" %>
  </c:if>
</div>

<%@ include file="../partials/admin-footer.jspf" %>
