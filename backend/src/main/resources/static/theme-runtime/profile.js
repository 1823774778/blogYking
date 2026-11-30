(() => {
  const page = document.querySelector('[data-profile-page]');
  if (!page) return;
  const form = page.querySelector('[data-profile-form]');
  const avatarInput = page.querySelector('[data-avatar-input]');
  const avatarValue = page.querySelector('[data-avatar-value]');
  const avatarBox = page.querySelector('[data-profile-avatar]');
  const errorBox = () => page.querySelector('[data-form-error]');
  const successBox = () => page.querySelector('[data-form-success]');

  function message(text, type = 'error') {
    const box = type === 'success' ? successBox() : errorBox();
    if (!box) return;
    box.textContent = text;
    box.hidden = !text;
  }

  async function request(path, options = {}) {
    const response = await fetch(path, { credentials: 'same-origin', ...options });
    let payload = null;
    try { payload = await response.json(); } catch {}
    if (!response.ok || (payload && payload.code !== undefined && payload.code !== 0)) {
      throw new Error((payload && payload.message) || '请求失败，请稍后再试');
    }
    return payload ? payload.data : null;
  }

  page.querySelector('[data-avatar-pick]')?.addEventListener('click', () => avatarInput?.click());

  avatarInput?.addEventListener('change', async () => {
    const file = avatarInput.files?.[0];
    if (!file) return;
    const data = new FormData();
    data.append('file', file);
    try {
      message('正在上传头像…', 'success');
      const uploaded = await request('/api/upload', { method: 'POST', body: data, headers: {} });
      if (uploaded?.url) {
        avatarValue.value = uploaded.url;
        avatarBox.innerHTML = '';
        const image = document.createElement('img');
        image.src = uploaded.url;
        image.alt = '';
        avatarBox.appendChild(image);
        message('头像已上传，记得保存', 'success');
      }
    } catch (error) {
      message(error.message);
    } finally {
      avatarInput.value = '';
    }
  });

  form?.addEventListener('submit', async (event) => {
    event.preventDefault();
    message('');
    const nickname = form.elements.nickname.value.trim();
    const bio = form.elements.bio.value.trim();
    const oldPassword = form.elements.oldPassword.value;
    const newPassword = form.elements.newPassword.value;
    const confirmPassword = form.elements.confirmPassword.value;
    if (!nickname) return message('昵称不能为空');
    if (newPassword && newPassword.length < 6) return message('新密码至少 6 位');
    if (newPassword !== confirmPassword) return message('两次输入的新密码不一致');
    if (newPassword && !oldPassword) return message('请输入原密码');
    const button = form.querySelector('button[type="submit"]');
    button.disabled = true;
    button.textContent = '保存中…';
    try {
      await request('/api/auth/profile', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          nickname,
          bio,
          avatar: avatarValue.value,
          oldPassword: newPassword ? oldPassword : null,
          newPassword: newPassword || null
        })
      });
      message('资料已保存', 'success');
      form.elements.oldPassword.value = '';
      form.elements.newPassword.value = '';
      form.elements.confirmPassword.value = '';
    } catch (error) {
      message(error.message);
    } finally {
      button.disabled = false;
      button.textContent = '保存修改';
    }
  });
})();
