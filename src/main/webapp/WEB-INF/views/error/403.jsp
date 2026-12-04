<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="homeUrl" value="/home" />
<c:url var="loginUrl" value="/login" />
<!doctype html>
<html lang="vi">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Không thể thực hiện yêu cầu</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
</head>
<body class="bg-body-tertiary">
<main class="container min-vh-100 d-flex align-items-center justify-content-center text-center">
  <div>
    <p class="display-1 fw-bold text-warning mb-0">403</p>
    <h1 class="h3">Bạn không thể truy cập khu vực này</h1>
    <p class="text-secondary">Tài khoản hiện tại không có quyền hoặc yêu cầu đã hết hạn.</p>
    <div class="d-flex gap-2 justify-content-center">
      <a class="btn btn-outline-secondary" href="${homeUrl}">Về trang chủ</a>
      <a class="btn btn-primary" href="${loginUrl}">Đăng nhập</a>
    </div>
  </div>
</main>
</body>
</html>
