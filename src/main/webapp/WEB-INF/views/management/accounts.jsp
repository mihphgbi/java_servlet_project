<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ include file="../partials/admin-header.jspf" %>
<c:url var="createAccountUrl" value="/admin/accounts/create" />

<div class="container">
  <div class="admin-page-header mb-4">
    <h1 class="admin-page-title mb-0">Quản lý tài khoản</h1>
    <a class="btn btn-brand" href="${createAccountUrl}">Tạo tài khoản</a>
  </div>

  <form class="admin-form-panel mb-4" method="get" action="${adminAccountsUrl}">
    <c:if test="${not empty pageSize}">
      <input type="hidden" name="size" value="<c:out value='${pageSize}' />">
    </c:if>
    <div class="row g-3 align-items-end">
      <div class="col-lg">
        <label class="form-label" for="accountSearch">Tìm theo tên</label>
        <input class="form-control ${not empty validationErrors.keyword ? 'is-invalid' : ''}"
               id="accountSearch" name="q" type="search" maxlength="150"
               value="<c:out value='${keyword}' />"
               aria-invalid="${not empty validationErrors.keyword}" aria-describedby="search-error">
        <div class="invalid-feedback" id="search-error"><c:out value="${validationErrors.keyword}" /></div>
      </div>
      <div class="col-sm-6 col-lg-3">
        <label class="form-label" for="accountRoleFilter">Vai trò</label>
        <select class="form-select ${not empty validationErrors.role ? 'is-invalid' : ''}"
                id="accountRoleFilter" name="role" data-auto-submit-filter
                aria-invalid="${not empty validationErrors.role}" aria-describedby="role-filter-error">
          <option value="">Tất cả vai trò</option>
          <c:forEach var="roleOption" items="${roleOptions}">
            <option value="${roleOption.name()}" ${selectedRole == roleOption.name() ? 'selected' : ''}>
              <c:out value="${roleOption}" />
            </option>
          </c:forEach>
        </select>
        <div class="invalid-feedback" id="role-filter-error"><c:out value="${validationErrors.role}" /></div>
      </div>
      <div class="col-sm-auto d-flex flex-wrap gap-2">
        <button class="btn btn-brand" type="submit">Tìm kiếm</button>
        <c:if test="${not empty keyword or not empty selectedRole}">
          <a class="btn btn-outline-secondary" href="${adminAccountsUrl}">Xóa bộ lọc</a>
        </c:if>
      </div>
    </div>
  </form>

  <c:choose>
    <c:when test="${not empty accountListError}">
      <div class="alert alert-danger" role="alert"><c:out value="${accountListError}" /></div>
    </c:when>
    <c:when test="${not empty accounts}">
      <div class="management-table-wrap table-responsive">
        <table class="table management-table admin-accounts-table align-middle mb-0"
               aria-label="Danh sách tài khoản">
          <thead>
          <tr>
            <th scope="col">Họ tên và email</th>
            <th scope="col">Vai trò</th>
            <th scope="col">Trạng thái</th>
            <c:if test="${showAccountCreator}">
              <th scope="col" class="d-none d-md-table-cell">Tạo bởi</th>
            </c:if>
            <th scope="col" class="text-end">Thao tác</th>
          </tr>
          </thead>
          <tbody>
          <c:forEach var="accountRow" items="${accounts}">
            <c:url var="editAccountUrl" value="/admin/accounts/edit">
              <c:param name="id" value="${accountRow.id}" />
            </c:url>
            <c:url var="deleteAccountUrl" value="/admin/accounts/delete" />
            <tr>
              <td class="admin-account-identity">
                <strong class="d-block"><c:out value="${accountRow.fullName}" /></strong>
                <span class="management-meta"><c:out value="${accountRow.email}" /></span>
                <c:if test="${showAccountCreator}">
                  <span class="management-meta d-block d-md-none mt-1">
                    Tạo bởi <c:out value="${accountRow.creatorName}" default="System" />
                  </span>
                </c:if>
              </td>
              <td><c:out value="${accountRow.role}" /></td>
              <td>
                <c:choose>
                  <c:when test="${accountRow.status == 'ACTIVE'}">Hoạt động</c:when>
                  <c:when test="${accountRow.status == 'LOCKED'}">Đã khóa</c:when>
                  <c:otherwise>Ngừng hoạt động</c:otherwise>
                </c:choose>
              </td>
              <c:if test="${showAccountCreator}">
                <td class="d-none d-md-table-cell">
                  <c:out value="${accountRow.creatorName}" default="System" />
                </td>
              </c:if>
              <td>
                <div class="d-flex flex-wrap justify-content-end gap-2">
                  <a class="btn btn-sm btn-outline-secondary" href="${editAccountUrl}">Xem / Sửa</a>
                  <c:if test="${accountRow.id != authenticatedUserId}">
                    <form action="${deleteAccountUrl}" method="post" accept-charset="UTF-8">
                      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}' />">
                      <input type="hidden" name="id" value="<c:out value='${accountRow.id}' />">
                      <button class="btn btn-sm btn-outline-danger" type="submit"
                              data-confirm="Xóa tài khoản này khỏi danh sách?">Xóa</button>
                    </form>
                  </c:if>
                </div>
              </td>
            </tr>
          </c:forEach>
          </tbody>
        </table>
      </div>
    </c:when>
    <c:when test="${empty validationErrors}">
      <p class="admin-form-panel mb-0">
        <c:choose>
          <c:when test="${not empty keyword or not empty selectedRole}">Không tìm thấy tài khoản phù hợp.</c:when>
          <c:otherwise>Không có tài khoản để hiển thị.</c:otherwise>
        </c:choose>
      </p>
    </c:when>
  </c:choose>

  <c:if test="${pageNumber > 1 or hasNextPage}">
    <c:if test="${pageNumber > 1}">
      <c:url var="previousPageUrl" value="/admin/accounts">
        <c:param name="q" value="${keyword}" />
        <c:param name="role" value="${selectedRole}" />
        <c:param name="page" value="${pageNumber - 1}" />
        <c:param name="size" value="${pageSize}" />
      </c:url>
      <c:if test="${pageNumber > 2}">
        <c:url var="firstPageUrl" value="/admin/accounts">
          <c:param name="q" value="${keyword}" />
          <c:param name="role" value="${selectedRole}" />
          <c:param name="size" value="${pageSize}" />
        </c:url>
      </c:if>
    </c:if>
    <c:if test="${hasNextPage}">
      <c:url var="nextPageUrl" value="/admin/accounts">
        <c:param name="q" value="${keyword}" />
        <c:param name="role" value="${selectedRole}" />
        <c:param name="page" value="${pageNumber + 1}" />
        <c:param name="size" value="${pageSize}" />
      </c:url>
    </c:if>
    <%@ include file="../partials/admin-pagination.jspf" %>
  </c:if>
</div>

<%@ include file="../partials/admin-footer.jspf" %>
