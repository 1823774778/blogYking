// 让 /links/apply 直接打开友链申请弹窗，而不是只显示友链列表。
(() => {
  if (location.pathname !== '/links/apply') return;
  const open = () => {
    const trigger = document.querySelector('[data-open-link-application]');
    const dialog = document.getElementById('link-application-dialog');
    if (dialog && !dialog.open) {
      if (trigger) trigger.click();
      if (!dialog.open && typeof dialog.showModal === 'function') {
        dialog.showModal();
        dialog.classList.add('is-open');
        document.documentElement.classList.add('link-dialog-open');
      }
    }
  };
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => setTimeout(open, 120));
  } else {
    setTimeout(open, 120);
  }
})();
