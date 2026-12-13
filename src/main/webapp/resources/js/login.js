const password = document.getElementById('password');
const toggle = document.getElementById('show-password');
toggle.addEventListener('click', () => {
    const show = password.type === 'password';
    password.type = show ? 'text' : 'password';
    toggle.setAttribute('aria-pressed', String(show));
});
document.querySelector('.code-refresh').addEventListener('click', () => {
    document.getElementById('codeImg').src = 'code.jsp?t=' + Date.now();
    const input = document.getElementById('code');
    input.value = '';
    input.focus();
});
