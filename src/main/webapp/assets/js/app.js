document.querySelectorAll("[data-password-toggle]").forEach((button) => {
  button.addEventListener("click", () => {
    const input = document.getElementById(button.dataset.passwordToggle);
    if (!input) {
      return;
    }

    const showPassword = input.type === "password";
    input.type = showPassword ? "text" : "password";
    button.textContent = showPassword ? "Ẩn" : "Hiện";
    button.setAttribute("aria-label", showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu");
    button.setAttribute("aria-pressed", String(showPassword));
  });
});

const verificationForm = document.querySelector("[data-verification-form]");
if (verificationForm) {
  const tokenInput = verificationForm.querySelector("[data-verification-token]");
  const errorMessage = document.querySelector("[data-verification-error]");
  const token = new URLSearchParams(window.location.hash.slice(1)).get("token") || "";

  if (/^[A-Za-z0-9_-]{43}$/.test(token) && tokenInput) {
    tokenInput.value = token;
    verificationForm.hidden = false;
    window.history.replaceState(null, "", window.location.pathname);
  } else if (errorMessage) {
    errorMessage.hidden = false;
  }
}
