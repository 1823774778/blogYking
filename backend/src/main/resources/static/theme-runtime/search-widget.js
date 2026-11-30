// Mochi 主题通过 window.SearchWidget.open() 打开搜索；这里用轻量浮层接管。
(() => {
  if (window.SearchWidget && typeof window.SearchWidget.open === 'function') return;

  function close() {
    const layer = document.querySelector('[data-deek-search-widget]');
    if (layer) layer.remove();
    document.documentElement.classList.remove('search-widget-open');
  }

  function open() {
    if (document.querySelector('[data-deek-search-widget]')) return;
    const layer = document.createElement('div');
    layer.dataset.deekSearchWidget = '1';
    layer.setAttribute('role', 'dialog');
    layer.setAttribute('aria-modal', 'true');
    layer.style.cssText = 'position:fixed;inset:0;z-index:99999;background:rgba(15,23,42,.48);backdrop-filter:blur(8px);display:flex;align-items:flex-start;justify-content:center;padding:16vh 20px 20px;';
    layer.innerHTML = `
      <div style="width:min(640px,100%);background:var(--site-card,#fff);color:var(--site-fg,#111827);border-radius:18px;box-shadow:0 24px 80px rgba(0,0,0,.28);padding:18px;">
        <form data-deek-search-form style="display:flex;gap:10px;align-items:center;">
          <input name="keyword" autocomplete="off" placeholder="搜索文章…" aria-label="搜索关键词"
            style="flex:1;min-width:0;border:1px solid rgba(100,116,139,.35);background:transparent;color:inherit;border-radius:12px;padding:12px 14px;font:inherit;outline:none;" />
          <button type="submit" style="border:0;border-radius:12px;padding:12px 18px;background:#2563eb;color:#fff;font:inherit;cursor:pointer;">搜索</button>
          <button type="button" data-deek-search-close style="border:0;background:transparent;color:inherit;font:inherit;opacity:.6;cursor:pointer;padding:8px;">关闭</button>
        </form>
        <p style="margin:10px 0 0;font-size:13px;opacity:.6;">输入关键词后回车，结果会在文章列表页展示。</p>
      </div>`;
    document.body.appendChild(layer);
    document.documentElement.classList.add('search-widget-open');
    const input = layer.querySelector('input');
    input?.focus();
    layer.querySelector('[data-deek-search-close]')?.addEventListener('click', close);
    layer.addEventListener('click', (event) => {
      if (event.target === layer) close();
    });
    layer.querySelector('form')?.addEventListener('submit', (event) => {
      event.preventDefault();
      const keyword = input?.value?.trim() || '';
      close();
      location.href = '/search?keyword=' + encodeURIComponent(keyword);
    });
    document.addEventListener('keydown', function onKey(event) {
      if (event.key === 'Escape') {
        close();
        document.removeEventListener('keydown', onKey);
      }
    });
  }

  window.SearchWidget = { open, close };
})();
