(() => {
    // 行内输入框通过 form 属性绑定到同行表单，reset 会同时恢复这些字段。
    document.querySelectorAll('form[data-row-form]').forEach(form => {
        const row = form.closest('tr');
        const edit = form.querySelector('[data-edit]');
        const cancel = form.querySelector('[data-cancel]');

        function setEditing(editing) {
            if (!editing) form.reset();
            row.querySelectorAll('[data-preview]').forEach(item => item.hidden = editing);
            row.querySelectorAll('[data-editor]').forEach(item => item.hidden = !editing);
            (editing ? row.querySelector('input[data-editor]') : edit).focus();
        }

        edit.addEventListener('click', () => setEditing(true));
        cancel.addEventListener('click', () => setEditing(false));
        row.addEventListener('keydown', event => {
            if (event.key === 'Escape' && !event.isComposing && edit.hidden) setEditing(false);
        });
    });

    const password = document.getElementById('initial-password');
    if (password) {
        window.addEventListener('pagehide', () => {
            password.textContent = '已隐藏';
        });
    }
    const teacherPassword = document.getElementById('teacher-password');
    if (teacherPassword) {
        teacherPassword.closest('dialog').addEventListener('close', () => {
            teacherPassword.value = '';
        });
    }
})();
