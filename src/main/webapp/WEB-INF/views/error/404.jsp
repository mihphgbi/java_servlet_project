<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="homeUrl" value="/home" />
<!doctype html>
<html lang="vi">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Không tìm thấy trang</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
</head>
<body class="bg-body-tertiary">
<main class="container min-vh-100 d-flex align-items-center justify-content-center text-center">
  <div>
    <p class="display-1 fw-bold text-primary mb-0">404</p>
    <h1 class="h3">Không tìm thấy trang</h1>
    <p class="text-secondary">Đường dẫn bạn yêu cầu không tồn tại hoặc đã được di chuyển.</p>
    <a class="btn btn-primary" href="${homeUrl}">Về trang chủ</a>
  </div>
</main>
</body>
</html>

