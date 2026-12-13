(() => {
    const account = document.querySelector('.account');
    if (account) {
        document.addEventListener('click', event => {
            if (!account.contains(event.target)) account.open = false;
        });
        document.addEventListener('keydown', event => {
            if (event.key === 'Escape' && account.open) {
                account.open = false;
                account.querySelector('summary').focus();
            }
        });
        account.addEventListener('focusout', event => {
            if (event.relatedTarget && !account.contains(event.relatedTarget)) account.open = false;
        });
    }

    // 窄屏按记录分组。字段名从表头读取，避免列名或顺序变动时两套视图不一致。
    document.querySelectorAll('.table-wrap table').forEach(table => {
        const headings = table.tHead?.rows[0].cells;
        if (!headings || headings.length < 4) return;
        const labels = Array.from(headings, th => th.textContent.trim());
        for (const row of table.tBodies[0].rows) {
            for (const cell of row.cells) {
                if (cell.colSpan === 1) cell.dataset.label = labels[cell.cellIndex];
            }
        }
        table.classList.add('records');
    });

    document.querySelectorAll('img[data-avatar]').forEach(image => {
        function showFallback() {
            image.hidden = true;
            const fallback = image.parentElement.querySelector('.avatar-fallback');
            if (fallback) fallback.hidden = false;
        }
        image.addEventListener('error', showFallback);
        if (image.complete && !image.naturalWidth) showFallback();
    });

    document.addEventListener('click', event => {
        const trigger = event.target.closest('[data-open-dialog], [data-close-dialog], a[data-confirm]');
        if (!trigger) return;
        if (trigger.hasAttribute('data-open-dialog')) {
            document.getElementById(trigger.dataset.openDialog).showModal();
        } else if (trigger.hasAttribute('data-close-dialog')) {
            trigger.closest('dialog').close();
        } else if (!window.confirm(trigger.dataset.confirm)) {
            event.preventDefault();
        }
    });
    document.addEventListener('submit', event => {
        const message = event.target.dataset.confirm;
        if (message && !window.confirm(message)) event.preventDefault();
    });
})();
