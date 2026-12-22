// Theme before React loads, so it never flashes. A file of its own: the security policy forbids inline scripts.
try { document.documentElement.dataset.theme = localStorage.getItem('pos.theme') || 'light' } catch {}
