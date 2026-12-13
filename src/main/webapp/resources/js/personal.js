(() => {
    const password = document.getElementById('password');
    const confirmation = document.getElementById('confirmation');

    function validatePassword() {
        password.setCustomValidity(password.value && !password.value.trim() ? '新密码不能全为空格' : '');
        confirmation.setCustomValidity(
            confirmation.value && confirmation.value !== password.value ? '两次输入的密码不一致' : ''
        );
    }

    password.form.addEventListener('input', validatePassword);
    password.form.addEventListener('submit', event => {
        validatePassword();
        if (!password.form.reportValidity()) event.preventDefault();
    });

    const dialog = document.getElementById('avatar-dialog');
    const fileInput = document.getElementById('fileInput');
    const preview = document.getElementById('avatar-preview');

    function clearPreview() {
        if (preview.src) URL.revokeObjectURL(preview.src);
        preview.removeAttribute('src');
        preview.hidden = true;
        fileInput.setCustomValidity('');
    }

    fileInput.addEventListener('change', () => {
        clearPreview();
        const file = fileInput.files[0];
        if (!file) return;
        if (!['image/jpeg', 'image/png', 'image/gif'].includes(file.type)) {
            fileInput.setCustomValidity('请选择 JPG、PNG 或 GIF 图片');
        } else if (!file.size || file.size > 10 * 1024 * 1024) {
            fileInput.setCustomValidity('图片不能为空或超过 10 MB');
        } else {
            preview.src = URL.createObjectURL(file);
            preview.hidden = false;
        }
        fileInput.reportValidity();
    });

    preview.addEventListener('error', () => {
        if (!preview.hasAttribute('src')) return;
        clearPreview();
        fileInput.setCustomValidity('无法读取图片，请重新选择');
        fileInput.reportValidity();
    });

    dialog.addEventListener('close', () => {
        clearPreview();
        fileInput.form.reset();
    });
})();
