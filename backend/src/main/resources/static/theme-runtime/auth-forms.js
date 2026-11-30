(() => {
  const root = document.querySelector('[data-auth-page]');
  if (!root) return;

  const page = root.dataset.authPage;
  const errorBox = () => root.querySelector('[data-form-error]');
  const successBox = () => root.querySelector('[data-form-success]');

  function message(text, type = 'error') {
    const box = type === 'success' ? successBox() : errorBox();
    if (!box) return;
    box.textContent = text;
    box.hidden = !text;
    if (type === 'success') {
      const other = errorBox();
      if (other) other.hidden = true;
    }
  }

  function clearMessages() {
    for (const box of root.querySelectorAll('[data-form-error], [data-form-success]')) {
      box.textContent = '';
      box.hidden = true;
    }
  }

  async function request(path, options = {}) {
    const response = await fetch(path, {
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...(options.headers || {}) },
      ...options
    });
    let payload = null;
    try {
      payload = await response.json();
    } catch {
      /* ignore */
    }
    if (!response.ok || (payload && payload.code !== undefined && payload.code !== 0)) {
      throw new Error((payload && payload.message) || '请求失败，请稍后再试');
    }
    return payload ? payload.data : null;
  }

  function buttonBusy(button, busy, text) {
    if (!button) return;
    if (busy) {
      button.dataset.label = button.textContent;
      button.textContent = text || '处理中…';
      button.disabled = true;
    } else {
      button.textContent = button.dataset.label || button.textContent;
      button.disabled = false;
    }
  }

  function persistAuth(data) {
    if (!data) return;
    if (data.token) localStorage.setItem('blog_token', data.token);
    if (data.user) localStorage.setItem('blog_user', JSON.stringify(data.user));
  }

  function clearLocalAuth() {
    localStorage.removeItem('blog_token');
    localStorage.removeItem('blog_user');
  }

  function redirectAfterAuth() {
    const params = new URLSearchParams(location.search);
    const target = params.get('redirect');
    location.href = target && target.startsWith('/') && !target.startsWith('//') ? target : '/';
  }

  if (page === 'login' && new URLSearchParams(location.search).has('logout')) {
    clearLocalAuth();
  }

  if (page === 'login') {
    const form = root.querySelector('form');
    form?.addEventListener('submit', async (event) => {
      event.preventDefault();
      clearMessages();
      const account = form.elements.account.value.trim();
      const password = form.elements.password.value;
      if (!account || !password) {
        message('请输入账号和密码');
        return;
      }
      const button = form.querySelector('button[type="submit"]');
      buttonBusy(button, true, '登录中…');
      try {
        const data = await request('/api/auth/login', { method: 'POST', body: JSON.stringify({ account, password }) });
        persistAuth(data);
        redirectAfterAuth();
      } catch (error) {
        message(error.message);
        buttonBusy(button, false);
      }
    });
  }

  if (page === 'register') {
    const form = root.querySelector('form');
    const captchaImage = root.querySelector('[data-captcha-image]');
    const captchaButton = root.querySelector('[data-refresh-captcha]');
    let captchaId = '';
    let countdownTimer = 0;

    async function refreshCaptcha() {
      if (!captchaButton) return;
      captchaButton.disabled = true;
      try {
        const data = await request('/api/auth/captcha');
        captchaId = data?.id || '';
        if (captchaImage) {
          captchaImage.innerHTML = '';
          const image = document.createElement('img');
          image.alt = '图形验证码';
          image.src = data?.image || '';
          captchaImage.appendChild(image);
        }
      } catch (error) {
        message(error.message);
      } finally {
        captchaButton.disabled = false;
      }
    }

    async function sendCode() {
      const email = form.elements.email.value.trim();
      if (!/^[\w.+-]+@[\w-]+(\.[\w-]+)+$/.test(email)) {
        message('先填写正确的邮箱，再获取验证码');
        return;
      }
      const button = root.querySelector('[data-send-code]');
      buttonBusy(button, true, '发送中…');
      try {
        await request('/api/auth/email-code', { method: 'POST', body: JSON.stringify({ email }) });
        message('验证码已发送，请检查邮箱（包括垃圾箱）', 'success');
        let seconds = 60;
        if (countdownTimer) clearInterval(countdownTimer);
        button.disabled = true;
        button.textContent = `${seconds}s 后重发`;
        countdownTimer = setInterval(() => {
          seconds -= 1;
          if (seconds <= 0) {
            clearInterval(countdownTimer);
            countdownTimer = 0;
            button.disabled = false;
            button.textContent = '获取验证码';
          } else {
            button.textContent = `${seconds}s 后重发`;
          }
        }, 1000);
      } catch (error) {
        message(error.message);
        buttonBusy(button, false);
      }
    }

    captchaButton?.addEventListener('click', refreshCaptcha);
    root.querySelector('[data-send-code]')?.addEventListener('click', sendCode);
    refreshCaptcha();

    form?.addEventListener('submit', async (event) => {
      event.preventDefault();
      clearMessages();
      const data = {
        email: form.elements.email.value.trim(),
        password: form.elements.password.value,
        confirm: form.elements.confirm?.value || '',
        emailCode: form.elements.emailCode?.value.trim() || '',
        inviteCode: form.elements.inviteCode?.value.trim() || '',
        captchaId,
        captchaAnswer: form.elements.captchaAnswer.value.trim()
      };
      if (!/^[\w.+-]+@[\w-]+(\.[\w-]+)+$/.test(data.email)) {
        message('邮箱格式不正确');
        return;
      }
      const needEmailCode = root.dataset.needEmailCode === 'true';
      const needInvite = root.dataset.needInvite === 'true';
      if (needEmailCode && !/^\d{6}$/.test(data.emailCode)) {
        message('请输入 6 位邮箱验证码');
        return;
      }
      if (needInvite && !data.inviteCode) {
        message('请输入邀请码');
        return;
      }
      if (!data.captchaAnswer) {
        message('请填写图片验证码的计算结果');
        return;
      }
      if (!captchaId) {
        message('验证码已失效，请点击图片刷新');
        return;
      }
      const minLength = Number(root.dataset.minPassword || 6);
      if (data.password.length < minLength) {
        message(`密码至少 ${minLength} 位`);
        return;
      }
      if (data.password !== data.confirm) {
        message('两次输入的密码不一致');
        return;
      }
      const button = form.querySelector('button[type="submit"]');
      buttonBusy(button, true, '注册中…');
      try {
        const result = await request('/api/auth/register', {
          method: 'POST',
          body: JSON.stringify({
            email: data.email,
            password: data.password,
            emailCode: needEmailCode ? data.emailCode : '',
            inviteCode: needInvite ? data.inviteCode : '',
            captchaId,
            captchaAnswer: data.captchaAnswer
          })
        });
        if (result?.token) {
          persistAuth(result);
          redirectAfterAuth();
          return;
        }
        form.hidden = true;
        const success = successBox();
        if (success) {
          success.hidden = false;
          success.innerHTML = '';
          const heading = document.createElement('strong');
          heading.textContent = root.dataset.needApproval === 'true' ? '注册申请已提交' : '注册成功';
          const text = document.createElement('p');
          text.textContent = root.dataset.needApproval === 'true'
            ? '管理员审核通过后即可登录。'
            : (root.dataset.successMessage || '注册成功，请使用邮箱和密码登录。');
          const link = document.createElement('a');
          link.className = 'tr-btn tr-btn-block';
          link.href = '/login';
          link.textContent = '前往登录';
          success.append(heading, text, link);
        }
      } catch (error) {
        message(error.message);
        await refreshCaptcha();
        buttonBusy(button, false);
      }
    });
  }

  if (page === 'forgot') {
    const form = root.querySelector('form');
    const result = root.querySelector('[data-forgot-result]');
    form?.addEventListener('submit', async (event) => {
      event.preventDefault();
      clearMessages();
      const email = form.elements.email.value.trim();
      if (!email) {
        message('请输入注册时使用的邮箱');
        return;
      }
      const button = form.querySelector('button[type="submit"]');
      buttonBusy(button, true, '发送中…');
      try {
        const data = await request('/api/auth/forgot-password', { method: 'POST', body: JSON.stringify({ email }) });
        if (result) {
          form.hidden = true;
          result.hidden = false;
          const text = result.querySelector('[data-forgot-message]');
          if (text) text.textContent = data?.message || '如果该邮箱已注册，我们已发送重置链接';
          const dev = result.querySelector('[data-forgot-dev]');
          if (dev) {
            dev.hidden = !data?.devLink;
            dev.textContent = data?.devLink ? `开发模式重置链接：${data.devLink}` : '';
          }
        }
      } catch (error) {
        message(error.message);
        buttonBusy(button, false);
      }
    });
  }

  if (page === 'reset') {
    const form = root.querySelector('form');
    const token = new URLSearchParams(location.search).get('token') || '';
    if (!token) message('链接缺少 token，请重新申请找回密码');
    form?.addEventListener('submit', async (event) => {
      event.preventDefault();
      clearMessages();
      if (!token) {
        message('链接缺少 token，请重新申请找回密码');
        return;
      }
      const password = form.elements.password.value;
      const confirm = form.elements.confirm.value;
      if (password.length < 6) {
        message('密码至少 6 位');
        return;
      }
      if (password !== confirm) {
        message('两次输入的密码不一致');
        return;
      }
      const button = form.querySelector('button[type="submit"]');
      buttonBusy(button, true, '提交中…');
      try {
        await request('/api/auth/reset-password', { method: 'POST', body: JSON.stringify({ token, password }) });
        form.hidden = true;
        const success = successBox();
        if (success) {
          success.hidden = false;
          success.innerHTML = '<strong>密码已重置</strong><p>现在可以使用新密码登录。</p><a class="tr-btn tr-btn-block" href="/login">去登录</a>';
        }
      } catch (error) {
        message(error.message);
        buttonBusy(button, false);
      }
    });
  }
})();
