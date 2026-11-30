<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="homeUrl" value="/home" />
<!doctype html>
<html lang="vi">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Lỗi hệ thống</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
</head>
<body class="bg-body-tertiary">
<main class="container min-vh-100 d-flex align-items-center justify-content-center text-center">
  <div>
    <p class="display-1 fw-bold text-danger mb-0">500</p>
    <h1 class="h3">Hệ thống đang gặp sự cố</h1>
    <p class="text-secondary">Vui lòng thử lại sau. Nếu lỗi tiếp tục, hãy liên hệ quản trị viên.</p>
    <a class="btn btn-primary" href="${homeUrl}">Về trang chủ</a>
  </div>
</main>
</body>
</html>

