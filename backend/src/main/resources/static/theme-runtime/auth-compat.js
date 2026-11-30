(function () {
  function bridge(form) {
    if (!form || form.id !== 'login-form') return;
    var plain = form.querySelector('#plainPassword');
    var hidden = form.querySelector('input[name="password"][type="hidden"]');
    if (plain && hidden && !hidden.value) {
      hidden.value = plain.value || '';
    }
  }
  document.addEventListener('submit', function (event) {
    bridge(event.target);
  }, true);
})();
