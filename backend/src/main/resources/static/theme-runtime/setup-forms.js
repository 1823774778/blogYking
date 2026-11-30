(() => {
  const page = document.querySelector('[data-setup-page]');
  if (!page) return;
  const form = page.querySelector('[data-setup-form]');
  const card = page.querySelector('[data-setup-card]');
  const errorBox = () => page.querySelector('[data-form-error]');
  const successBox = () => page.querySelector('[data-form-success]');

  function message(text, type = 'error') {
    const box = type === 'success' ? successBox() : errorBox();
    if (!box) return;
    box.textContent = text;
    box.hidden = !text;
  }

  async function request(path, options = {}) {
    const response = await fetch(path, {
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      ...options
    });
    let payload = null;
    try { payload = await response.json(); } catch {}
    if (!response.ok || (payload && payload.code !== undefined && payload.code !== 0)) {
      throw new Error((payload && payload.message) || '请求失败，请稍后再试');
    }
    return payload ? payload.data : null;
  }

  const dbType = form.elements.dbType;
  const mysqlFields = page.querySelector('[data-mysql-fields]');
  const redisEnabled = form.elements.redisEnabled;
  const redisFields = page.querySelector('[data-redis-fields]');
  const sync = () => {
    mysqlFields.hidden = dbType.value !== 'mysql';
    redisFields.hidden = !redisEnabled.checked;
  };
  dbType.addEventListener('change', sync);
  redisEnabled.addEventListener('change', sync);
  sync();

  request('/api/setup/status').then((status) => {
    if (status && status.required === false) location.href = '/';
  }).catch(() => {});

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    message('');
    const f = form.elements;
    const username = f.username.value.trim();
    const email = f.email.value.trim();
    const password = f.password.value;
    const confirm = f.confirm.value;
    if (!/^[A-Za-z0-9_]{3,20}$/.test(username)) return message('管理员用户名需为 3-20 位字母、数字或下划线');
    if (!/^[\w.+-]+@[\w-]+(\.[\w-]+)+$/.test(email)) return message('管理员邮箱格式不正确');
    if (password.length < 6) return message('管理员密码至少 6 位');
    if (password !== confirm) return message('两次输入的密码不一致');
    if (dbType.value === 'mysql' && (!f.mysqlHost.value.trim() || !f.mysqlDatabase.value.trim() || !f.mysqlUsername.value.trim())) {
      return message('启用 MySQL 时，地址、数据库名、用户名必须填写');
    }
    if (redisEnabled.checked && !f.redisHost.value.trim()) return message('启用 Redis 时，地址必须填写');

    const payload = {
      admin: { username, email, nickname: f.nickname.value.trim(), password },
      mysql: {
        enabled: dbType.value === 'mysql',
        host: f.mysqlHost.value.trim(),
        port: Number(f.mysqlPort.value) || 3306,
        database: f.mysqlDatabase.value.trim(),
        username: f.mysqlUsername.value.trim(),
        password: f.mysqlPassword.value
      },
      redis: {
        enabled: redisEnabled.checked,
        host: f.redisHost.value.trim(),
        port: Number(f.redisPort.value) || 6379,
        password: f.redisPassword.value,
        database: Number(f.redisDatabase.value) || 0
      }
    };
    const button = form.querySelector('button[type="submit"]');
    button.disabled = true;
    button.textContent = '初始化中…';
    try {
      await request('/api/setup/complete', { method: 'POST', body: JSON.stringify(payload) });
      card.innerHTML = `<span class="tr-eyebrow">Ready</span><h1>初始化完成</h1><p>管理员账号已创建。现在可以登录并开始写第一篇文章。</p><a class="tr-btn tr-btn-block" href="/login">去登录</a>`;
    } catch (error) {
      message(error.message);
      button.disabled = false;
      button.textContent = '完成初始化';
    }
  });
})();
