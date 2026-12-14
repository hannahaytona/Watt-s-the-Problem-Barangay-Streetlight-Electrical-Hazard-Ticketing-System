import { initializeCustomDropdowns } from './custom-dropdown.js';

(() => {
    const REPEAT_DELAY = 420;
    const REPEAT_INTERVAL = 70;
    const ALL_CATEGORIES = '__all__';

    const initializeQuantityPicker = (picker) => {
        const hidden = picker.querySelector('[data-quantity-input]');
        const display = picker.querySelector('[data-quantity-display]');
        if (!hidden || !display) {
            return null;
        }
        const minus = picker.querySelector('[data-quantity-step="-1"]');
        const plus = picker.querySelector('[data-quantity-step="1"]');
        const chips = [...picker.querySelectorAll('[data-quantity-chip]')];
        const error = picker.querySelector('[data-quantity-error]');
        const serverError = picker.querySelector('[data-quantity-server-error]');
        const min = Number.parseInt(picker.dataset.min ?? '0', 10) || 0;
        const fallback = Number.parseInt(picker.dataset.default ?? String(min), 10);
        let max = null;
        let value = Number.parseInt(hidden.value, 10);
        if (!Number.isFinite(value)) {
            value = Number.isFinite(fallback) ? fallback : min;
        }
        value = Math.max(min, value);
        let interacted = false;

        const sync = () => {
            hidden.value = String(value);
            display.textContent = String(value);
            display.setAttribute('aria-valuenow', String(value));
            display.setAttribute('aria-valuemin', String(min));
            if (max === null) {
                display.removeAttribute('aria-valuemax');
            } else {
                display.setAttribute('aria-valuemax', String(max));
            }
            if (minus) {
                minus.disabled = value <= min;
            }
            if (plus) {
                plus.disabled = max !== null && value >= max;
            }
            chips.forEach((chip) => {
                chip.classList.toggle('quantity-picker__chip--active',
                    Number.parseInt(chip.dataset.quantityChip, 10) === value);
            });
            const over = max !== null && value > max;
            const serverErrorVisible = Boolean(serverError && !serverError.hidden);
            error.hidden = !over || (!interacted && serverErrorVisible);
        };

        const markInteracted = () => {
            interacted = true;
            if (serverError) {
                serverError.hidden = true;
            }
        };

        const setValue = (next) => {
            const bounded = Math.max(min, next);
            if (bounded === value) {
                return;
            }
            value = bounded;
            sync();
        };

        const step = (delta) => {
            if (delta > 0 && max !== null) {
                if (value >= max) {
                    return;
                }
                setValue(Math.min(max, value + delta));
                return;
            }
            setValue(value + delta);
        };

        const userStep = (delta) => {
            markInteracted();
            step(delta);
        };

        const bindStepButton = (button, delta) => {
            if (!button) {
                return;
            }
            let delayTimer = null;
            let repeatTimer = null;
            let pointerHandled = false;
            const stopRepeat = () => {
                window.clearTimeout(delayTimer);
                window.clearInterval(repeatTimer);
                delayTimer = null;
                repeatTimer = null;
            };
            button.addEventListener('pointerdown', (event) => {
                if (event.button !== 0) {
                    return;
                }
                pointerHandled = true;
                userStep(delta);
                stopRepeat();
                delayTimer = window.setTimeout(() => {
                    repeatTimer = window.setInterval(() => step(delta), REPEAT_INTERVAL);
                }, REPEAT_DELAY);
            });
            button.addEventListener('click', () => {
                if (pointerHandled) {
                    pointerHandled = false;
                    return;
                }
                userStep(delta);
            });
            button.addEventListener('pointerleave', stopRepeat);
            button.addEventListener('pointercancel', stopRepeat);
            window.addEventListener('pointerup', stopRepeat);
            window.addEventListener('pointercancel', stopRepeat);
        };

        bindStepButton(minus, -1);
        bindStepButton(plus, 1);

        display.addEventListener('keydown', (event) => {
            if (event.key === 'ArrowUp') {
                event.preventDefault();
                userStep(1);
            } else if (event.key === 'ArrowDown') {
                event.preventDefault();
                userStep(-1);
            } else if (event.key === 'Home') {
                event.preventDefault();
                markInteracted();
                setValue(min);
            } else if (event.key === 'End' && max !== null) {
                event.preventDefault();
                markInteracted();
                setValue(max);
            }
        });

        chips.forEach((chip) => {
            chip.addEventListener('click', () => {
                const chipValue = Number.parseInt(chip.dataset.quantityChip, 10);
                if (!Number.isFinite(chipValue)) {
                    return;
                }
                markInteracted();
                setValue(chipValue);
            });
        });

        const sourceId = picker.dataset.stockSource;
        if (sourceId) {
            const source = document.getElementById(sourceId);
            if (source) {
                const applyStock = (fromUser) => {
                    const option = source.selectedOptions?.[0];
                    const rawStock = option?.dataset.stock;
                    const stock = rawStock === undefined || rawStock === ''
                        ? null
                        : Number.parseInt(rawStock, 10);
                    max = Number.isFinite(stock) ? stock : null;
                    if (fromUser) {
                        markInteracted();
                    }
                    sync();
                };
                source.addEventListener('change', () => applyStock(true));
                applyStock(false);
            }
        }

        sync();
        return {
            setValue,
            reset: () => {
                markInteracted();
                value = fallback;
                sync();
            }
        };
    };

    const quantityPickers = new Map();
    document.querySelectorAll('[data-quantity-picker]').forEach((picker) => {
        const api = initializeQuantityPicker(picker);
        const input = picker.querySelector('[data-quantity-input]');
        if (api && input?.id) {
            quantityPickers.set(input.id, api);
        }
    });

    const setupStockParts = ({ categorySelectId, partSelectId, quantityInputId }) => {
        const categorySelect = document.getElementById(categorySelectId);
        const partSelect = document.getElementById(partSelectId);
        if (!categorySelect || !partSelect) {
            return null;
        }
        const field = partSelect.closest('.ticket-dialog__field');
        const quantityPicker = quantityPickers.get(quantityInputId) || null;
        const parts = [...partSelect.options]
            .filter((option) => option.value)
            .map((option) => ({
                id: option.value,
                name: option.dataset.partName || option.textContent.split('·')[0].trim(),
                category: option.dataset.category || '',
                stock: Number.parseInt(option.dataset.stock ?? '0', 10) || 0
            }))
            .sort((first, second) => first.name.localeCompare(second.name, undefined, { sensitivity: 'base' }));

        const render = ({ preselect = '', resetQuantity = false } = {}) => {
            const category = categorySelect.value;
            const hasCategory = category !== '';
            const visibleParts = !hasCategory
                ? []
                : category === ALL_CATEGORIES
                    ? parts
                    : parts.filter((part) => part.category === category);
            const canSelect = visibleParts.length > 0;
            const placeholderText = !hasCategory
                ? 'Choose a category first'
                : canSelect ? 'Choose a part' : 'No parts in this category';

            const wrapper = partSelect.closest('.custom-dropdown');
            if (wrapper) {
                wrapper.parentNode.insertBefore(partSelect, wrapper);
                wrapper.remove();
            }
            partSelect.innerHTML = '';
            const placeholder = document.createElement('option');
            placeholder.value = '';
            placeholder.dataset.placeholder = 'true';
            placeholder.textContent = placeholderText;
            partSelect.append(placeholder);
            visibleParts.forEach((part) => {
                const option = document.createElement('option');
                option.value = part.id;
                option.dataset.category = part.category;
                option.dataset.stock = String(part.stock);
                option.dataset.partName = part.name;
                option.textContent = `${part.name} · ${part.stock} pcs`;
                partSelect.append(option);
            });
            partSelect.value = canSelect && visibleParts.some((part) => part.id === preselect)
                ? preselect
                : '';
            partSelect.disabled = !canSelect;
            delete partSelect.dataset.customDropdownInitialized;
            partSelect.classList.remove('custom-dropdown__native');
            partSelect.removeAttribute('aria-hidden');
            initializeCustomDropdowns();

            const rebuiltWrapper = partSelect.closest('.custom-dropdown');
            const trigger = rebuiltWrapper?.querySelector('[data-custom-dropdown-trigger]');
            if (trigger) {
                trigger.disabled = !canSelect;
                trigger.setAttribute('aria-disabled', String(!canSelect));
            }
            rebuiltWrapper?.classList.toggle('custom-dropdown--disabled', !canSelect);

            if (resetQuantity) {
                partSelect.dispatchEvent(new Event('change', { bubbles: true }));
                quantityPicker?.reset();
            }
        };

        categorySelect.addEventListener('change', () => {
            render({ resetQuantity: true });
        });

        render({ preselect: partSelect.value });

        return {
            applyPreselect: (partId) => {
                const part = parts.find((candidate) => candidate.id === partId);
                if (!part) {
                    return;
                }
                categorySelect.value = part.category;
                render({ preselect: part.id, resetQuantity: true });
            }
        };
    };

    const stockInParts = setupStockParts({
        categorySelectId: 'stock-in-category',
        partSelectId: 'stock-in-item',
        quantityInputId: 'stock-in-quantity-value'
    });
    const stockOutParts = setupStockParts({
        categorySelectId: 'stock-out-category',
        partSelectId: 'stock-out-item',
        quantityInputId: 'stock-out-quantity-value'
    });

    const preselectFromRow = (profile) => (button) => {
        const partId = button.dataset.partId;
        if (partId) {
            profile?.applyPreselect(partId);
        }
    };

    const bindDialog = (dialogSelector, openSelector, onOpen) => {
        const dialog = document.querySelector(dialogSelector);
        if (!dialog) {
            return null;
        }
        document.querySelectorAll(openSelector).forEach((button) => {
            button.addEventListener('click', () => {
                onOpen?.(button);
                dialog.showModal();
            });
        });
        dialog.querySelectorAll('[data-dialog-close]').forEach((button) => {
            button.addEventListener('click', () => dialog.close());
        });
        if (dialog.dataset.open === 'true') {
            dialog.showModal();
        }
        return dialog;
    };

    bindDialog('#stock-in-dialog', '[data-stock-in-open]', preselectFromRow(stockInParts));
    bindDialog('#stock-out-dialog', '[data-stock-out-open]', preselectFromRow(stockOutParts));
    const addDialog = bindDialog('#add-part-dialog', '[data-add-part-open]');

    const syncOtherCategoryField = (select, field) => {
        if (field) {
            field.hidden = select.value !== 'Other';
        }
    };

    const bindOtherCategoryField = (dialog, selectId) => {
        const select = dialog?.querySelector(`#${selectId}`);
        const field = dialog?.querySelector('[data-other-category-field]');
        if (!select) {
            return;
        }
        select.addEventListener('change', () => syncOtherCategoryField(select, field));
        syncOtherCategoryField(select, field);
    };

    bindOtherCategoryField(addDialog, 'add-part-category');

    const editDialog = document.querySelector('#edit-part-dialog');
    const editForm = editDialog?.querySelector('form');
    const editOtherField = editDialog?.querySelector('[data-other-category-field]');
    const editFields = {
        name: editForm?.querySelector('#edit-part-name'),
        sku: editForm?.querySelector('#edit-part-sku'),
        category: editForm?.querySelector('#edit-part-category'),
        otherCategory: editForm?.querySelector('#edit-part-other-category'),
        quantity: editForm?.querySelector('#edit-part-quantity'),
        reorderLevel: editForm?.querySelector('#edit-part-reorder')
    };
    const knownCategories = ['Lighting', 'Controls', 'Hardware', 'Electrical', 'Other'];

    editFields.category?.addEventListener('change', () => {
        syncOtherCategoryField(editFields.category, editOtherField);
    });
    syncOtherCategoryField(editFields.category, editOtherField);

    document.querySelectorAll('[data-edit-part-open]').forEach((button) => {
        button.addEventListener('click', () => {
            if (!editDialog || !editForm) {
                return;
            }
            if (button.dataset.editUrl) {
                editForm.action = button.dataset.editUrl;
            }
            const savedCategory = button.dataset.partCategory || '';
            const isKnownCategory = knownCategories.includes(savedCategory);
            editFields.name.value = button.dataset.partName || '';
            editFields.category.value = isKnownCategory ? savedCategory : 'Other';
            editFields.otherCategory.value = isKnownCategory ? '' : savedCategory;
            editFields.category.dispatchEvent(new Event('change', { bubbles: true }));
            editFields.sku.textContent = button.dataset.partSku || '';
            editFields.quantity.value = button.dataset.partQuantity || '0';
            editFields.reorderLevel.value = button.dataset.partReorder || '1';
            editDialog.showModal();
        });
    });
    editDialog?.querySelectorAll('[data-dialog-close]').forEach((button) => {
        button.addEventListener('click', () => editDialog.close());
    });
    if (editDialog?.dataset.open === 'true') {
        editDialog.showModal();
    }

    const filterForm = document.querySelector('[data-inventory-filter]');
    if (filterForm) {
        filterForm.querySelectorAll('select').forEach((select) => {
            select.addEventListener('change', () => filterForm.requestSubmit());
        });
        filterForm.querySelector('input[type="search"]')?.addEventListener('keydown', (event) => {
            if (event.key === 'Enter') {
                event.preventDefault();
                filterForm.requestSubmit();
            }
        });
    }
})();
