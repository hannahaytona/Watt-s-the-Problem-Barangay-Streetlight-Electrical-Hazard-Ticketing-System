import { initializeCustomDropdowns } from './custom-dropdown.js';

(() => {
    initializeCustomDropdowns();
    const toggle = document.querySelector('[data-sidebar-toggle]');
    const sidebar = document.querySelector('#workspace-sidebar');
    const backdrop = document.querySelector('[data-sidebar-close]');
    const search = document.querySelector('#workspace-search');
    const ticketDialog = document.querySelector('#new-ticket-dialog');

    document.querySelectorAll('[data-success-banner], [data-error-banner]').forEach((banner) => {
        const dismiss = () => banner.remove();
        banner.querySelector('[data-success-dismiss], [data-error-dismiss]')?.addEventListener('click', dismiss);
        window.setTimeout(dismiss, 5000);
    });

    const setDrawerOpen = (open) => {
        document.body.classList.toggle('drawer-open', open);
        toggle?.setAttribute('aria-expanded', String(open));
        backdrop.hidden = !open;
    };

    if (toggle && sidebar && backdrop) {
        toggle.addEventListener('click', () => {
            setDrawerOpen(toggle.getAttribute('aria-expanded') !== 'true');
        });
        backdrop.addEventListener('click', () => setDrawerOpen(false));
        sidebar.querySelectorAll('a').forEach((link) => {
            link.addEventListener('click', () => setDrawerOpen(false));
        });
        document.addEventListener('keydown', (event) => {
            if (event.key === 'Escape') {
                setDrawerOpen(false);
            }
        });
        window.matchMedia('(min-width: 901px)').addEventListener('change', () => setDrawerOpen(false));
    }

    document.addEventListener('keydown', (event) => {
        if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
            event.preventDefault();
            search?.focus();
        }
    });

    document.querySelectorAll('[data-ticket-dialog-open]').forEach((button) => {
        button.addEventListener('click', () => ticketDialog?.showModal());
    });
    document.querySelectorAll('[data-ticket-dialog-close]').forEach((button) => {
        button.addEventListener('click', () => ticketDialog?.close());
    });
    if (ticketDialog?.dataset.open === 'true') {
        ticketDialog.showModal();
    }

    const hazardDialog = document.querySelector('#new-hazard-dialog');
    document.querySelectorAll('[data-hazard-dialog-open]').forEach((button) => {
        button.addEventListener('click', () => hazardDialog?.showModal());
    });
    hazardDialog?.querySelectorAll('[data-dialog-close]').forEach((button) => {
        button.addEventListener('click', () => hazardDialog.close());
    });
    if (hazardDialog?.dataset.open === 'true') {
        hazardDialog.showModal();
    }

    const dangerToggle = document.querySelector('[data-hazard-danger-toggle]');
    const dangerWarning = document.querySelector('[data-hazard-danger-warning]');
    dangerToggle?.addEventListener('change', () => {
        if (dangerWarning) {
            dangerWarning.hidden = !dangerToggle.checked;
        }
    });

    const bindActionDialog = (dialogId, openSelector) => {
        const dialog = document.querySelector(dialogId);
        document.querySelectorAll(openSelector).forEach((button) => {
            button.addEventListener('click', () => dialog?.showModal());
        });
        dialog?.querySelectorAll('[data-dialog-close]').forEach((button) => {
            button.addEventListener('click', () => dialog.close());
        });
        if (dialog?.dataset.open === 'true') {
            dialog.showModal();
        }
    };

    bindActionDialog('#ticket-status-dialog', '[data-ticket-status-open]');
    bindActionDialog('#ticket-edit-dialog', '[data-ticket-edit-open]');
    bindActionDialog('#ticket-delete-dialog', '[data-ticket-delete-open]');
    bindActionDialog('#add-electrician-dialog', '[data-electrician-open]');
    bindActionDialog('#follow-up-dialog', '[data-follow-up-open]');


    const svgNamespace = 'http://www.w3.org/2000/svg';
    const createSvgElement = (name, attributes) => {
        const element = document.createElementNS(svgNamespace, name);
        Object.entries(attributes).forEach(([key, value]) => element.setAttribute(key, value));
        return element;
    };

    const parseCounts = (value) => value.split(',').map(Number).filter(Number.isFinite);

    const donutColors = ['#E4B323', '#5576B5', '#E98B34', '#45A276'];
    document.querySelectorAll('.status-donut').forEach((donut) => {
        const counts = parseCounts(donut.dataset.statusCounts);
        const total = counts.reduce((sum, count) => sum + count, 0);
        const segments = donut.querySelector('[data-donut-segments]');
        if (!total || !segments) {
            return;
        }

        const radius = 78;
        const circumference = 2 * Math.PI * radius;
        let offset = 0;
        counts.forEach((count, index) => {
            const arcLength = count / total * circumference;
            segments.append(createSvgElement('circle', {
                class: 'status-donut__segment', cx: 110, cy: 110, r: radius,
                stroke: donutColors[index],
                'stroke-dasharray': `${Math.max(0, arcLength - 2)} ${circumference}`,
                'stroke-dashoffset': -offset
            }));
            offset += arcLength;
        });
    });
})();