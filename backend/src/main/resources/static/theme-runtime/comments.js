(() => {
  const widgets = document.querySelectorAll('[data-halo-comment]');
  if (!widgets.length) return;

  const esc = (value) => String(value ?? '').replace(/[&<>"']/g, (ch) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[ch]));

  const token = () => localStorage.getItem('blog_token') || '';

  const api = async (url, options = {}) => {
    const headers = { ...(options.headers || {}) };
    if (token()) headers.Authorization = `Bearer ${token()}`;
    const response = await fetch(url, { credentials: 'same-origin', ...options, headers });
    const body = await response.json().catch(() => null);
    if (!response.ok || !body || body.code !== 0) {
      throw new Error((body && body.message) || '请求失败');
    }
    return body.data;
  };

  const item = (comment, replies, postId) => {
    const children = replies.get(comment.id) || [];
    return `<li class="halo-comment-item" id="comment-${comment.id}">
      <div class="halo-comment-head"><strong>${esc(comment.nickname || '访客')}</strong>
      <span>${esc((comment.createdAt || '').replace('T', ' ').slice(0, 16))}</span></div>
      <p>${esc(comment.content)}</p>
      <button class="halo-comment-reply" type="button" data-reply-to="${comment.id}">回复</button>
      ${children.length ? `<ul class="halo-comment-children">${children.map((r) => item(r, new Map(), postId)).join('')}</ul>` : ''}
    </li>`;
  };

  const mount = (widget) => {
    const name = widget.dataset.name || '';
    const postId = (name.match(/post-(\d+)/) || [])[1];
    if (!postId) {
      widget.innerHTML = '<p class="halo-comment-empty">评论组件需要在文章页使用。</p>';
      return;
    }
    let replyTo = null;
    const render = async () => {
      widget.innerHTML = '<p class="halo-comment-loading">正在加载评论…</p>';
      try {
        const comments = await api(`/api/posts/${postId}/comments`);
        const replies = new Map();
        (comments || []).forEach((comment) => {
          if (comment.parentId) {
            if (!replies.has(comment.parentId)) replies.set(comment.parentId, []);
            replies.get(comment.parentId).push(comment);
          }
        });
        const roots = (comments || []).filter((comment) => !comment.parentId);
        const authed = Boolean(token());
        widget.innerHTML = `<div class="halo-comment-box">
          <p class="halo-comment-count">${comments.length} 条评论</p>
          ${roots.length ? `<ul class="halo-comment-list">${roots.map((comment) => item(comment, replies, postId)).join('')}</ul>` : '<p class="halo-comment-empty">还没有评论，来说两句吧。</p>'}
          ${authed ? `<form class="halo-comment-form">
            <div class="halo-comment-form-head"><strong>${replyTo ? '回复评论' : '写下评论'}</strong>${replyTo ? '<button type="button" data-cancel-reply>取消回复</button>' : ''}</div>
            <textarea name="content" rows="3" maxlength="1000" placeholder="友善交流，支持 Markdown 文本…"></textarea>
            <div class="halo-comment-form-actions"><span data-comment-status></span><button type="submit">发表评论</button></div>
          </form>` : `<a class="halo-comment-login" href="/login?redirect=${encodeURIComponent(location.pathname)}">登录后参与评论</a>`}
        </div>`;
        const form = widget.querySelector('.halo-comment-form');
        if (form) {
          form.addEventListener('submit', async (event) => {
            event.preventDefault();
            const status = form.querySelector('[data-comment-status]');
            const content = form.querySelector('textarea').value.trim();
            if (!content) {
              status.textContent = '请先写点内容';
              return;
            }
            if (status) status.textContent = '提交中…';
            try {
              await api(`/api/posts/${postId}/comments`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ content, parentId: replyTo })
              });
              replyTo = null;
              await render();
            } catch (error) {
              if (status) status.textContent = error.message;
            }
          });
        }
        widget.querySelectorAll('[data-reply-to]').forEach((button) => {
          button.addEventListener('click', () => {
            replyTo = Number(button.dataset.replyTo);
            const form = widget.querySelector('.halo-comment-form textarea');
            form?.focus();
            form?.scrollIntoView({ behavior: 'smooth', block: 'center' });
          });
        });
        widget.querySelector('[data-cancel-reply]')?.addEventListener('click', () => {
          replyTo = null;
          render();
        });
      } catch (error) {
        widget.innerHTML = `<p class="halo-comment-empty">评论暂时不可用：${esc(error.message)}</p>`;
      }
    };
    render();
  };

  widgets.forEach(mount);
})();
