document.querySelectorAll("[data-flash-toast]").forEach((toast) => {
  window.setTimeout(() => toast.remove(), 2000);
});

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

document.querySelectorAll("[data-confirm]").forEach((button) => {
  button.addEventListener("click", (event) => {
    if (!window.confirm(button.dataset.confirm)) {
      event.preventDefault();
    }
  });
});

document.querySelectorAll("[data-auto-submit-filter]").forEach((filter) => {
  filter.addEventListener("change", () => filter.form?.requestSubmit());
});

document.querySelectorAll("[data-product-carousel]").forEach((carousel) => {
  const track = carousel.querySelector("[data-carousel-track]");
  const previous = carousel.querySelector("[data-carousel-previous]");
  const next = carousel.querySelector("[data-carousel-next]");
  if (!track || !previous || !next) {
    return;
  }

  const scroll = (direction) => {
    const item = track.querySelector(".product-carousel-item");
    const distance = item ? item.getBoundingClientRect().width + 20 : track.clientWidth * 0.8;
    track.scrollBy({ left: direction * distance, behavior: "smooth" });
  };

  previous.addEventListener("click", () => scroll(-1));
  next.addEventListener("click", () => scroll(1));
});

document.querySelectorAll("[data-inline-editor]").forEach((editor) => {
  const start = editor.querySelector("[data-inline-start]");
  const cancel = editor.querySelector("[data-inline-cancel]");
  const controls = Array.from(editor.querySelectorAll("[data-inline-input] input, [data-inline-input] select, [data-inline-input] textarea"));
  const originalValues = controls.map((control) => ({
    control,
    value: control.dataset.initialValue ?? control.value,
    checked: control.dataset.initialChecked === undefined ? control.checked : control.dataset.initialChecked === "true",
  }));

  const setEditing = (editing, focus = false) => {
    editor.dataset.editing = String(editing);
    editor.querySelectorAll("[data-inline-view], [data-inline-start]").forEach((element) => {
      element.hidden = editing;
    });
    editor.querySelectorAll("[data-inline-input], [data-inline-actions]").forEach((element) => {
      element.hidden = !editing;
    });
    controls.forEach((control) => { control.disabled = !editing; });
    start?.setAttribute("aria-expanded", String(editing));
    if (editing && focus) {
      (controls.find((control) => control.classList.contains("is-invalid")) || controls[0])?.focus();
    }
  };

  start?.addEventListener("click", () => setEditing(true, true));
  cancel?.addEventListener("click", () => {
    originalValues.forEach(({ control, value, checked }) => {
      if (control.type === "checkbox") {
        control.checked = checked;
      } else {
        control.value = value;
      }
      control.classList.remove("is-invalid");
      control.setAttribute("aria-invalid", "false");
    });
    editor.querySelectorAll("[data-inline-error]").forEach((error) => { error.hidden = true; });
    setEditing(false);
    start?.focus();
  });

  setEditing(editor.dataset.editing === "true");
});

document.querySelectorAll("[data-product-image-uploader]").forEach((uploader) => {
  const input = uploader.querySelector("[data-product-image-input]");
  const preview = uploader.querySelector("[data-new-image-preview]");
  const clientError = uploader.querySelector("[data-product-image-client-error]");
  const existingPreview = uploader.querySelector("[data-existing-image-preview]");
  const removeChoice = uploader.querySelector("[data-remove-existing-image]");
  const maxImageSizeMb = Number.parseInt(uploader.dataset.maxImageSizeMb || "5", 10);
  const allowedImageTypes = new Set(["image/jpeg", "image/png", "image/webp"]);
  let previewUrl;

  if (!input || !preview || !clientError) {
    return;
  }

  const setError = (message = "") => {
    clientError.textContent = message;
    clientError.hidden = !message;
  };

  const clearPreview = () => {
    if (previewUrl) {
      URL.revokeObjectURL(previewUrl);
      previewUrl = undefined;
    }
    preview.replaceChildren();
    if (existingPreview) {
      existingPreview.hidden = false;
    }
  };

  const renderPreview = () => {
    clearPreview();
    const file = input.files?.[0];
    if (file) {
      previewUrl = URL.createObjectURL(file);

      const card = document.createElement("div");
      card.className = "product-image-preview-card";

      const image = document.createElement("img");
      image.src = previewUrl;
      image.alt = file.name;

      const filename = document.createElement("span");
      filename.className = "product-image-filename";
      filename.textContent = file.name;

      card.append(image, filename);
      preview.append(card);
      if (existingPreview) {
        existingPreview.hidden = true;
      }
    }
  };

  input.addEventListener("change", () => {
    if (input.files.length > 1) {
      input.value = "";
      clearPreview();
      setError("Mỗi sản phẩm chỉ được tải lên 1 ảnh.");
      return;
    }
    const file = input.files[0];
    if (file && (!allowedImageTypes.has(file.type) || file.size === 0 || file.size > maxImageSizeMb * 1024 * 1024)) {
      input.value = "";
      clearPreview();
      setError(`Chỉ chấp nhận JPEG, PNG hoặc WebP, tối đa ${maxImageSizeMb} MB mỗi ảnh.`);
      return;
    }
    setError();
    renderPreview();
  });

  const updateRemovedState = () => {
    const card = removeChoice.closest("[data-existing-image]");
    card?.classList.toggle("is-removed", removeChoice.checked);
  };
  if (removeChoice) {
    removeChoice.addEventListener("change", updateRemovedState);
    updateRemovedState();
  }
});
