(() => {
  const widgets = document.querySelectorAll('[data-halo-comment]');
  if (!widgets.length) return;

  const esc = (value) => String(value ?? '').replace(/[&<>"']/g, (ch) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[ch]));

  const api = async (url, options = {}) => {
    const response = await fetch(url, { credentials: 'same-origin', ...options });
    const body = await response.json().catch(() => null);
    if (!response.ok || !body || body.code !== 0) {
      throw new Error((body && body.message) || '请求失败');
    }
    return body.data;
  };

  const item = (comment, replies) => {
    const children = replies.get(comment.id) || [];
    return `<li class="halo-comment-item" id="comment-${comment.id}">
      <div class="halo-comment-head"><strong>${esc(comment.nickname || '访客')}</strong>
      <span>${esc((comment.createdAt || '').replace('T', ' ').slice(0, 16))}</span></div>
      <p>${esc(comment.content)}</p>
      ${children.length ? `<ul class="halo-comment-children">${children.map((r) => item(r, new Map())).join('')}</ul>` : ''}
    </li>`;
  };

  const mount = (widget) => {
    const name = widget.dataset.name || '';
    const postId = (name.match(/post-(\d+)/) || [])[1];
    if (!postId) {
      widget.innerHTML = '<p class="halo-comment-empty">评论组件需要在文章页使用。</p>';
      return;
    }
    widget.innerHTML = '<p class="halo-comment-loading">正在加载评论…</p>';
    api(`/api/posts/${postId}/comments`).then((comments) => {
      const replies = new Map();
      (comments || []).forEach((comment) => {
        if (comment.parentId) {
          if (!replies.has(comment.parentId)) replies.set(comment.parentId, []);
          replies.get(comment.parentId).push(comment);
        }
      });
      const roots = (comments || []).filter((comment) => !comment.parentId);
      widget.innerHTML = `<div class="halo-comment-box">
        <p class="halo-comment-count">${comments.length} 条评论</p>
        ${roots.length ? `<ul class="halo-comment-list">${roots.map((comment) => item(comment, replies)).join('')}</ul>` : '<p class="halo-comment-empty">还没有评论，来说两句吧。</p>'}
        <a class="halo-comment-login" href="/login?redirect=${encodeURIComponent(location.pathname)}">登录后参与评论</a>
      </div>`;
    }).catch((error) => {
      widget.innerHTML = `<p class="halo-comment-empty">评论暂时不可用：${esc(error.message)}</p>`;
    });
  };

  widgets.forEach(mount);
})();
