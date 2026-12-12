(function (window) {
    'use strict';

    const NAME_ALLOWED_PATTERN = /^[A-Za-z](?:[A-Za-z .'-]*[A-Za-z.])?$/;
    const NAME_DISALLOWED_CHARS_GLOBAL = /[^A-Za-z .'-]/g;
    const NAME_DISALLOWED_CHARS_TEST = /[^A-Za-z .'-]/;
    const PHONE_NON_DIGIT_GLOBAL = /[^0-9]/g;
    const PHONE_NON_DIGIT_TEST = /[^0-9]/;
    const INDIAN_MOBILE_PATTERN = /^[6-9][0-9]{9}$/;

    function injectStylesOnce() {
        if (document.getElementById('customer-validation-styles')) return;
        const style = document.createElement('style');
        style.id = 'customer-validation-styles';
        style.textContent = [
            '.field-validation-error { display: none; color: #dc2626; font-size: 12px; font-weight: 600; margin-top: 5px; line-height: 1.35; }',
            '.field-validation-error.visible { display: block; }',
            'input.input-validation-invalid { border-color: #dc2626 !important; box-shadow: 0 0 0 3px rgba(220, 38, 38, 0.12) !important; }'
        ].join('\n');
        document.head.appendChild(style);
    }

    function validateCustomerName(rawValue) {
        const trimmed = (rawValue || '').trim();
        if (!trimmed) {
            return {
                valid: false,
                cleaned: '',
                message: 'Customer Name is required.'
            };
        }
        if (NAME_DISALLOWED_CHARS_TEST.test(trimmed)) {
            return {
                valid: false,
                cleaned: trimmed,
                message: 'Customer Name must contain only letters, spaces, initials (.), hyphens (-), and apostrophes (\'). Numbers and special characters are not allowed.'
            };
        }
        if (trimmed.length > 150) {
            return {
                valid: false,
                cleaned: trimmed,
                message: 'Customer Name must not exceed 150 characters.'
            };
        }
        if (!NAME_ALLOWED_PATTERN.test(trimmed)) {
            return {
                valid: false,
                cleaned: trimmed,
                message: 'Enter a valid Customer Name starting with a letter.'
            };
        }
        return {
            valid: true,
            cleaned: trimmed,
            message: ''
        };
    }

    function validatePhoneNumber(rawValue) {
        const trimmed = (rawValue || '').trim();
        if (!trimmed) {
            return {
                valid: false,
                cleaned: '',
                message: 'Phone Number is required.'
            };
        }
        if (PHONE_NON_DIGIT_TEST.test(trimmed)) {
            return {
                valid: false,
                cleaned: trimmed,
                message: 'Phone Number must contain numeric digits only.'
            };
        }
        if (!/^[6-9]/.test(trimmed)) {
            return {
                valid: false,
                cleaned: trimmed,
                message: 'Phone Number must be a valid 10-digit Indian mobile number starting with 6, 7, 8, or 9.'
            };
        }
        if (!INDIAN_MOBILE_PATTERN.test(trimmed)) {
            return {
                valid: false,
                cleaned: trimmed,
                message: 'Phone Number must be exactly 10 digits.'
            };
        }
        return {
            valid: true,
            cleaned: trimmed,
            message: ''
        };
    }

    function showFieldError(inputEl, errorEl, message) {
        injectStylesOnce();
        if (inputEl) {
            inputEl.classList.add('input-validation-invalid');
            inputEl.setAttribute('aria-invalid', 'true');
        }
        if (errorEl) {
            errorEl.textContent = message || '';
            errorEl.classList.toggle('visible', Boolean(message));
        }
    }

    function clearFieldError(inputEl, errorEl) {
        if (inputEl) {
            inputEl.classList.remove('input-validation-invalid');
            inputEl.removeAttribute('aria-invalid');
        }
        if (errorEl) {
            errorEl.textContent = '';
            errorEl.classList.remove('visible');
        }
    }

    function replaceValueKeepingCaret(inputEl, sanitized, stripRegex) {
        const original = inputEl.value;
        if (sanitized === original) return;
        let nextCaret = sanitized.length;
        try {
            const pos = inputEl.selectionStart;
            if (typeof pos === 'number') {
                const keptBeforeCaret = original.slice(0, pos).replace(stripRegex, '').length;
                nextCaret = Math.min(keptBeforeCaret, sanitized.length);
            }
        } catch (e) { }
        inputEl.value = sanitized;
        if (document.activeElement === inputEl) {
            try {
                inputEl.setSelectionRange(nextCaret, nextCaret);
            } catch (e) { }
        }
    }

    function attachCustomerFieldValidation(config) {
        injectStylesOnce();
        const nameInput = config && config.nameInput;
        const nameErrorEl = config && config.nameErrorEl;
        const phoneInput = config && config.phoneInput;
        const phoneErrorEl = config && config.phoneErrorEl;

        if (nameInput) {
            nameInput.setAttribute('maxlength', '150');
            nameInput.addEventListener('input', function () {
                const raw = nameInput.value || '';
                const hadDisallowed = NAME_DISALLOWED_CHARS_TEST.test(raw);
                if (hadDisallowed) {
                    const sanitized = raw.replace(NAME_DISALLOWED_CHARS_GLOBAL, '');
                    replaceValueKeepingCaret(nameInput, sanitized, NAME_DISALLOWED_CHARS_GLOBAL);
                    showFieldError(
                        nameInput,
                        nameErrorEl,
                        'Customer Name must contain only letters, spaces, initials (.), hyphens (-), and apostrophes (\'). Numbers and special characters are not allowed.'
                    );
                    return;
                }
                const check = validateCustomerName(raw);
                if (check.valid || (!raw.trim() && nameInput.dataset.touched !== 'true')) {
                    clearFieldError(nameInput, nameErrorEl);
                } else if (nameInput.dataset.touched === 'true') {
                    showFieldError(nameInput, nameErrorEl, check.message);
                }
            });

            nameInput.addEventListener('blur', function () {
                nameInput.dataset.touched = 'true';
                const check = validateCustomerName(nameInput.value);
                if (!check.valid) {
                    showFieldError(nameInput, nameErrorEl, check.message);
                } else {
                    clearFieldError(nameInput, nameErrorEl);
                }
            });
        }

        if (phoneInput) {
            phoneInput.setAttribute('inputmode', 'numeric');
            phoneInput.setAttribute('maxlength', '10');
            phoneInput.setAttribute('pattern', '[6-9][0-9]{9}');

            phoneInput.addEventListener('input', function () {
                const raw = phoneInput.value || '';
                const hadNonDigits = PHONE_NON_DIGIT_TEST.test(raw);
                const digitsOnly = raw.replace(PHONE_NON_DIGIT_GLOBAL, '');
                const hadOverflow = digitsOnly.length > 10;
                const sanitized = digitsOnly.slice(0, 10);

                if (sanitized !== raw) {
                    replaceValueKeepingCaret(phoneInput, sanitized, PHONE_NON_DIGIT_GLOBAL);
                }

                if (hadNonDigits) {
                    showFieldError(phoneInput, phoneErrorEl, 'Phone Number must contain numeric digits only.');
                    return;
                }
                if (hadOverflow) {
                    showFieldError(phoneInput, phoneErrorEl, 'Phone Number cannot exceed 10 digits.');
                    return;
                }
                if (sanitized.length > 0 && !/^[6-9]/.test(sanitized)) {
                    showFieldError(
                        phoneInput,
                        phoneErrorEl,
                        'Phone Number must be a valid 10-digit Indian mobile number starting with 6, 7, 8, or 9.'
                    );
                    return;
                }
                const check = validatePhoneNumber(sanitized);
                if (check.valid || (!sanitized && phoneInput.dataset.touched !== 'true')) {
                    clearFieldError(phoneInput, phoneErrorEl);
                } else if (phoneInput.dataset.touched === 'true') {
                    showFieldError(phoneInput, phoneErrorEl, check.message);
                } else {
                    clearFieldError(phoneInput, phoneErrorEl);
                }
            });

            phoneInput.addEventListener('blur', function () {
                phoneInput.dataset.touched = 'true';
                const check = validatePhoneNumber(phoneInput.value);
                if (!check.valid) {
                    showFieldError(phoneInput, phoneErrorEl, check.message);
                } else {
                    clearFieldError(phoneInput, phoneErrorEl);
                }
            });
        }
    }

    function validateCustomerFormFields(config) {
        injectStylesOnce();
        const nameInput = config && config.nameInput;
        const nameErrorEl = config && config.nameErrorEl;
        const phoneInput = config && config.phoneInput;
        const phoneErrorEl = config && config.phoneErrorEl;

        let firstInvalidInput = null;
        let firstErrorMessage = '';

        if (nameInput) {
            nameInput.dataset.touched = 'true';
            const nameCheck = validateCustomerName(nameInput.value);
            if (!nameCheck.valid) {
                showFieldError(nameInput, nameErrorEl, nameCheck.message);
                firstInvalidInput = nameInput;
                firstErrorMessage = nameCheck.message;
            } else {
                clearFieldError(nameInput, nameErrorEl);
            }
        }

        if (phoneInput) {
            phoneInput.dataset.touched = 'true';
            const phoneCheck = validatePhoneNumber(phoneInput.value);
            if (!phoneCheck.valid) {
                showFieldError(phoneInput, phoneErrorEl, phoneCheck.message);
                if (!firstInvalidInput) {
                    firstInvalidInput = phoneInput;
                    firstErrorMessage = phoneCheck.message;
                }
            } else {
                clearFieldError(phoneInput, phoneErrorEl);
            }
        }

        return {
            valid: !firstInvalidInput,
            firstInvalidInput: firstInvalidInput,
            message: firstErrorMessage
        };
    }

    window.CustomerValidation = {
        validateCustomerName: validateCustomerName,
        validatePhoneNumber: validatePhoneNumber,
        attachCustomerFieldValidation: attachCustomerFieldValidation,
        validateCustomerFormFields: validateCustomerFormFields,
        showFieldError: showFieldError,
        clearFieldError: clearFieldError
    };
})(window);
