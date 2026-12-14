export function initializeCustomDropdowns() {
    const selects = [...document.querySelectorAll('select[data-custom-dropdown]')]
        .filter((select) => select.dataset.customDropdownInitialized !== 'true');
    const dropdowns = selects.map((select) => {
        select.dataset.customDropdownInitialized = 'true';
        const wrapper = select.closest('.custom-dropdown') || document.createElement('div');
        wrapper.classList.add('custom-dropdown');
        const dialog = select.closest('dialog');
        if (select.classList.contains('ticket-filter-select')) {
            wrapper.classList.add('custom-dropdown--filter');
        } else if (dialog?.classList.contains('ticket-dialog')) {
            wrapper.classList.add('custom-dropdown--dialog');
        }

        if (select.parentElement !== wrapper) {
            select.parentNode.insertBefore(wrapper, select);
            wrapper.append(select);
        }

        const label = select.labels?.[0];
        if (label && !label.id) {
            label.id = `${select.id}-label`;
        }

        const trigger = wrapper.querySelector('[data-custom-dropdown-trigger]') || document.createElement('button');
        trigger.id = trigger.id || `${select.id}-trigger`;
        trigger.type = 'button';
        trigger.classList.add('custom-dropdown__trigger');
        trigger.setAttribute('aria-haspopup', 'listbox');
        trigger.setAttribute('aria-expanded', 'false');
        trigger.setAttribute('aria-controls', `${select.id}-options`);
        if (label) {
            trigger.setAttribute('aria-labelledby', `${label.id} ${select.id}-value`);
        } else if (select.getAttribute('aria-label')) {
            trigger.setAttribute('aria-label', select.getAttribute('aria-label'));
        }
        ['aria-describedby', 'aria-invalid'].forEach((attribute) => {
            if (select.hasAttribute(attribute)) {
                trigger.setAttribute(attribute, select.getAttribute(attribute));
            }
        });

        let value = trigger.querySelector('.custom-dropdown__value');
        if (!value) {
            value = document.createElement('span');
            trigger.append(value);
        }
        value.id = value.id || `${select.id}-value`;
        value.classList.add('custom-dropdown__value');

        if (!trigger.querySelector('svg')) {
            const chevron = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
            chevron.setAttribute('viewBox', '0 0 24 24');
            chevron.setAttribute('fill', 'none');
            chevron.setAttribute('aria-hidden', 'true');
            chevron.setAttribute('focusable', 'false');
            const chevronPath = document.createElementNS('http://www.w3.org/2000/svg', 'path');
            chevronPath.setAttribute('d', 'm7 10 5 5 5-5');
            chevronPath.setAttribute('stroke', 'currentColor');
            chevronPath.setAttribute('stroke-width', '1.8');
            chevronPath.setAttribute('stroke-linecap', 'round');
            chevronPath.setAttribute('stroke-linejoin', 'round');
            chevron.append(chevronPath);
            trigger.append(chevron);
        }

        const listbox = document.createElement('ul');
        listbox.id = `${select.id}-options`;
        listbox.className = 'custom-dropdown__options';
        listbox.setAttribute('role', 'listbox');
        listbox.hidden = true;
        if (select.options.length > 6) {
            listbox.classList.add('custom-dropdown__options--scrollable');
        }
        if (label) {
            listbox.setAttribute('aria-labelledby', label.id);
        }

        [...select.options].forEach((nativeOption, index) => {
            const option = document.createElement('li');
            option.id = `${select.id}-option-${index}`;
            option.setAttribute('role', 'option');
            option.setAttribute('aria-selected', 'false');
            option.tabIndex = -1;
            option.dataset.value = nativeOption.value;
            if (nativeOption.disabled) {
                option.setAttribute('aria-disabled', 'true');
            }
            if (nativeOption.dataset.placeholder === 'true') {
                option.dataset.placeholder = 'true';
            }

            const optionLabel = document.createElement('span');
            optionLabel.textContent = nativeOption.textContent.trim();
            option.append(optionLabel);

            const check = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
            check.setAttribute('viewBox', '0 0 16 16');
            check.setAttribute('fill', 'none');
            check.setAttribute('aria-hidden', 'true');
            check.setAttribute('focusable', 'false');
            const checkPath = document.createElementNS('http://www.w3.org/2000/svg', 'path');
            checkPath.setAttribute('d', 'm3 8 3.2 3.2L13 4.5');
            checkPath.setAttribute('stroke', 'currentColor');
            checkPath.setAttribute('stroke-width', '1.8');
            checkPath.setAttribute('stroke-linecap', 'round');
            checkPath.setAttribute('stroke-linejoin', 'round');
            check.append(checkPath);
            option.append(check);
            listbox.append(option);
        });

        if (!trigger.parentElement) {
            wrapper.prepend(trigger);
        }
        const isDialogDropdown = wrapper.classList.contains('custom-dropdown--dialog');
        if (isDialogDropdown) {
            wrapper.append(listbox);
        } else {
            document.body.append(listbox);
        }

        select.classList.add('custom-dropdown__native');
        select.tabIndex = -1;
        select.setAttribute('aria-hidden', 'true');

        const options = [...listbox.querySelectorAll('[role="option"]')];
        const enabledOptions = options.filter((option) => option.getAttribute('aria-disabled') !== 'true');
        const selectedOption = () => options.find((option) => option.dataset.value === select.value) || options[0];

        const syncSelection = () => {
            const selected = selectedOption();
            value.textContent = selected?.querySelector('span')?.textContent || '';
            trigger.classList.toggle('custom-dropdown__trigger--placeholder', selected?.dataset.placeholder === 'true');
            options.forEach((option) => option.setAttribute('aria-selected', String(option === selected)));
        };

        const placeListbox = () => {
            if (isDialogDropdown || listbox.hidden) {
                return;
            }
            const rect = trigger.getBoundingClientRect();
            const gap = 6;
            const below = window.innerHeight - rect.bottom - gap;
            const above = rect.top - gap;
            const desiredHeight = Math.min(240, listbox.scrollHeight);
            const openBelow = below >= desiredHeight || below >= above;
            const availableHeight = Math.max(0, Math.min(240, openBelow ? below : above));
            listbox.style.left = `${rect.left}px`;
            listbox.style.width = `${rect.width}px`;
            listbox.style.maxHeight = `${availableHeight}px`;
            listbox.style.top = `${openBelow ? rect.bottom + gap : Math.max(0, rect.top - gap - availableHeight)}px`;
        };

        let isOpen = false;
        const close = (restoreFocus = false) => {
            isOpen = false;
            listbox.hidden = true;
            trigger.setAttribute('aria-expanded', 'false');
            options.forEach((option) => option.removeAttribute('data-active'));
            document.removeEventListener('scroll', placeListbox, true);
            window.removeEventListener('resize', placeListbox);
            if (restoreFocus) {
                trigger.focus();
            }
        };

        const focusOption = (option) => {
            options.forEach((item) => item.removeAttribute('data-active'));
            option.setAttribute('data-active', 'true');
            option.focus();
        };

        const open = (option = selectedOption()) => {
            if (isOpen || !enabledOptions.length) {
                return;
            }
            isOpen = true;
            listbox.hidden = false;
            trigger.setAttribute('aria-expanded', 'true');
            placeListbox();
            if (!isDialogDropdown) {
                document.addEventListener('scroll', placeListbox, true);
                window.addEventListener('resize', placeListbox);
            }
            focusOption(enabledOptions.includes(option) ? option : enabledOptions[0]);
        };

        const choose = (option) => {
            if (!option || option.getAttribute('aria-disabled') === 'true') {
                return;
            }
            select.value = option.dataset.value;
            select.dispatchEvent(new Event('change', { bubbles: true }));
            syncSelection();
            close(true);
        };

        syncSelection();
        select.addEventListener('change', syncSelection);
        trigger.addEventListener('click', () => {
            if (isOpen) {
                close();
            } else {
                open();
            }
        });
        trigger.addEventListener('keydown', (event) => {
            if (event.key === 'Enter' || event.key === ' ') {
                event.preventDefault();
                if (isOpen) {
                    choose(options.find((option) => option.dataset.active === 'true') || selectedOption());
                } else {
                    open();
                }
            } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
                event.preventDefault();
                const currentIndex = enabledOptions.indexOf(selectedOption());
                const direction = event.key === 'ArrowDown' ? 1 : -1;
                open(enabledOptions[(currentIndex + direction + enabledOptions.length) % enabledOptions.length]);
            }
        });
        listbox.addEventListener('keydown', (event) => {
            const activeIndex = enabledOptions.indexOf(document.activeElement);
            if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
                event.preventDefault();
                const direction = event.key === 'ArrowDown' ? 1 : -1;
                focusOption(enabledOptions[(activeIndex + direction + enabledOptions.length) % enabledOptions.length]);
            } else if (event.key === 'Enter' || event.key === ' ') {
                event.preventDefault();
                choose(enabledOptions[activeIndex]);
            } else if (event.key === 'Escape') {
                event.preventDefault();
                event.stopPropagation();
                close(true);
            } else if (event.key === 'Tab') {
                close(true);
            }
        });
        options.forEach((option) => {
            option.addEventListener('focus', () => {
                options.forEach((item) => item.removeAttribute('data-active'));
                option.setAttribute('data-active', 'true');
            });
            option.addEventListener('click', () => choose(option));
        });
        document.addEventListener('pointerdown', (event) => {
            if (!wrapper.contains(event.target) && !listbox.contains(event.target)) {
                close();
            }
        });
        dialog?.addEventListener('cancel', () => close());
        dialog?.addEventListener('close', () => close());

        return { close };
    });

    return dropdowns;
}