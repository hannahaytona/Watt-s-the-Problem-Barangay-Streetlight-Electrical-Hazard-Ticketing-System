(() => {
    "use strict";

    const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;
    const PH_MOBILE_PATTERN = /^(?:09\d{9}|\+639\d{9})$/;

    const VALIDATED_FIELDS = {
        login: ["email", "password"],
        register: [
            "barangayName",
            "city",
            "province",
            "contactName",
            "position",
            "email",
            "mobile",
            "password",
            "confirmPassword",
            "authorized"
        ]
    };

    const getErrorElement = (form, name) =>
        form.querySelector(`[data-error-for="${name}"]`);

    const getLabelText = (input) => {
        if (input.id) {
            const label = document.querySelector(`label[for="${CSS.escape(input.id)}"]`);
            if (label) {
                return label.textContent.trim().replace(/\s+/g, " ");
            }
        }
        return input.name;
    };

    const setFieldError = (form, input, message) => {
        const hasError = Boolean(message);
        input.classList.toggle("is-invalid", hasError);

        if (hasError) {
            input.setAttribute("aria-invalid", "true");
        } else {
            input.removeAttribute("aria-invalid");
        }

        const errorElement = getErrorElement(form, input.name);
        if (!errorElement) {
            return;
        }

        errorElement.textContent = message;
        errorElement.hidden = !hasError;
    };

    const validateField = (form, input) => {
        const isRegister = form.dataset.authForm === "register";
        const value = input.type === "checkbox" ? "" : input.value.trim();

        switch (input.name) {
            case "email":
                if (!value) {
                    return "Email address is required.";
                }
                if (!EMAIL_PATTERN.test(value)) {
                    return "Enter a valid email address.";
                }
                return "";

            case "password":
                if (!value) {
                    return "Password is required.";
                }
                if (isRegister && value.length < 8) {
                    return "Password must be at least 8 characters.";
                }
                return "";

            case "confirmPassword":
                if (!value) {
                    return "Please confirm your password.";
                }
                if (value !== form.elements.namedItem("password").value) {
                    return "Passwords do not match.";
                }
                return "";

            case "mobile": {
                if (!value) {
                    return "Mobile number is required.";
                }
                const normalized = value.replace(/[\s-]/g, "");
                if (!PH_MOBILE_PATTERN.test(normalized)) {
                    return "Enter a valid PH mobile number (09XXXXXXXXX or +639XXXXXXXXX).";
                }
                return "";
            }

            case "authorized":
                return input.checked
                    ? ""
                    : "Please confirm that you are an authorized representative of this barangay.";

            default:
                return value ? "" : `${getLabelText(input)} is required.`;
        }
    };

    document.querySelectorAll("[data-auth-form]").forEach((form) => {
        const fieldNames = VALIDATED_FIELDS[form.dataset.authForm] || [];
        const fields = fieldNames
            .map((name) => form.elements.namedItem(name))
            .filter(Boolean);

        // Preserve server-rendered errors until the user changes that field.
        fields.forEach((input) => {
            const errorElement = getErrorElement(form, input.name);
            if (errorElement && !errorElement.hidden) {
                input.dataset.serverError = "true";
            }
        });

        const validateAndRender = (input) => {
            const message = validateField(form, input);
            setFieldError(form, input, message);
            return message;
        };

        const isTracked = (input) =>
            input instanceof HTMLInputElement && fieldNames.includes(input.name);

        form.addEventListener("focusout", (event) => {
            const input = event.target;
            if (!isTracked(input) || input.dataset.serverError === "true") {
                return;
            }
            validateAndRender(input);
        });

        form.addEventListener("input", (event) => {
            const input = event.target;
            if (!isTracked(input)) {
                return;
            }

            input.dataset.serverError = "false";

            if (input.classList.contains("is-invalid")) {
                validateAndRender(input);
            }

            if (input.name === "password") {
                const confirmation = form.elements.namedItem("confirmPassword");
                if (confirmation && confirmation.classList.contains("is-invalid")) {
                    validateAndRender(confirmation);
                }
            }
        });

        form.addEventListener("change", (event) => {
            const input = event.target;
            if (isTracked(input) && input.type === "checkbox") {
                input.dataset.serverError = "false";
                validateAndRender(input);
            }
        });

        form.addEventListener("submit", (event) => {
            let firstInvalid = null;

            fields.forEach((input) => {
                input.dataset.serverError = "false";
                const message = validateAndRender(input);
                if (message && !firstInvalid) {
                    firstInvalid = input;
                }
            });

            if (firstInvalid) {
                event.preventDefault();
                firstInvalid.focus();
                return;
            }

            const submitButton = form.querySelector('button[type="submit"]');
            if (submitButton) {
                submitButton.dataset.originalLabel =
                    submitButton.dataset.originalLabel || submitButton.textContent.trim();
                submitButton.disabled = true;
                submitButton.classList.add("is-loading");
                submitButton.setAttribute("aria-busy", "true");

                if (submitButton.dataset.loadingLabel) {
                    submitButton.textContent = submitButton.dataset.loadingLabel;
                }
            }

            form.setAttribute("aria-busy", "true");
        });
    });

    document.querySelectorAll("[data-password-toggle]").forEach((button) => {
        const input = document.getElementById(button.getAttribute("aria-controls"));
        if (!(input instanceof HTMLInputElement)) {
            return;
        }

        const eyeIcon = button.querySelector(".icon-eye");
        const eyeOffIcon = button.querySelector(".icon-eye-off");

        button.addEventListener("click", () => {
            const isVisible = input.type === "text";
            input.type = isVisible ? "password" : "text";

            const nowVisible = input.type === "text";
            button.setAttribute("aria-pressed", String(nowVisible));
            button.setAttribute("aria-label", nowVisible ? "Hide password" : "Show password");

            if (eyeIcon) {
                eyeIcon.hidden = nowVisible;
            }
            if (eyeOffIcon) {
                eyeOffIcon.hidden = !nowVisible;
            }
        });
    });

    window.addEventListener("pageshow", () => {
        document.querySelectorAll(".btn-primary.is-loading").forEach((button) => {
            button.disabled = false;
            button.classList.remove("is-loading");
            button.removeAttribute("aria-busy");
            if (button.dataset.originalLabel) {
                button.textContent = button.dataset.originalLabel;
            }
        });
    });
})();
