(() => {
  const productGrid = document.querySelector('#products');
  const familySelect = document.querySelector('#family-select');
  const queryInput = document.querySelector('#query');
  const cart = new Map();
  let allProducts = [];
  let orderPending = false;
  let searchController;
  let searchTimer;

  function applyTheme(theme) {
    document.documentElement.dataset.theme = theme;
    document.querySelector('meta[name="theme-color"]').content = theme === 'bright' ? '#edf2f8' : '#0b1220';
    document.querySelectorAll('[data-theme-choice]').forEach(button => {
      button.setAttribute('aria-pressed', String(button.dataset.themeChoice === theme));
    });
  }
  function themeNotice(message) {
    const notice = document.querySelector('#theme-notice');
    notice.textContent = message;
    notice.hidden = !message;
  }
  try {
    const saved = localStorage.getItem('rad-shopping-center-theme') ?? localStorage.getItem('rad-product-operations-theme');
    if (saved === 'dark' || saved === 'bright') applyTheme(saved);
    else if (saved !== null) themeNotice('The saved color mode is not supported. Dark mode is active; choose a mode to replace it.');
  } catch {
    themeNotice('Your browser blocks saved preferences. Color mode will apply to this page only.');
  }
  document.querySelectorAll('[data-theme-choice]').forEach(button => button.addEventListener('click', () => {
    applyTheme(button.dataset.themeChoice);
    try {
      localStorage.setItem('rad-shopping-center-theme', button.dataset.themeChoice);
      themeNotice('');
    } catch {
      themeNotice('Color mode changed, but your browser could not save the preference.');
    }
  }));

  async function api(path, options = {}) {
    const response = await fetch(path, { ...options, headers: { 'Content-Type': 'application/json', ...options.headers } });
    const text = await response.text();
    let data;
    try { data = text ? JSON.parse(text) : null; }
    catch { throw new Error(`The API returned an unreadable response (${response.status}).`); }
    if (!response.ok) {
      const error = new Error(data?.detail || data?.message || `Request failed (${response.status}).`);
      error.status = response.status;
      throw error;
    }
    return data;
  }
  function stockFor(product) { return product.available; }
  function node(tag, className, text) {
    const element = document.createElement(tag);
    if (className) element.className = className;
    if (text !== undefined) element.textContent = text;
    return element;
  }
  function showCartNotice(message) {
    const notice = document.querySelector('#cart-notice');
    notice.textContent = message;
    notice.hidden = !message;
  }
  function clearOrderMessage() { document.querySelector('#order-message').hidden = true; }
  function announce(message) { document.querySelector('#cart-announcement').textContent = message; }
  function updateMetrics() {
    document.querySelector('#catalog-source').textContent = 'Loaded through your API';
    document.querySelector('#metric-products').textContent = String(allProducts.length);
    document.querySelector('#metric-families').textContent = String(new Set(allProducts.map(product => product.family)).size);
    document.querySelector('#metric-units').textContent = String(allProducts.reduce((sum, product) => sum + stockFor(product), 0));
  }
  function renderProducts(products) {
    productGrid.replaceChildren();
    document.querySelector('#result-count').textContent = `${products.length} ${products.length === 1 ? 'product' : 'products'} shown`;
    if (!products.length) {
      productGrid.append(node('p', 'empty-state', 'No products match. Try another keyword or category.'));
      return;
    }
    for (const product of products) {
      const article = node('article', 'product-card');
      const visual = node('div', 'product-image');
      const img = node('img'); img.src = product.imageUrl; img.alt = product.name; img.loading = 'lazy';
      img.addEventListener('error', () => {
        img.hidden = true;
        visual.prepend(node('span', 'image-fallback', `${product.model} - image unavailable`));
      }, { once: true });
      const credit = node('a', 'image-credit', 'View on RAD');
      credit.href = product.productUrl; credit.target = '_blank'; credit.rel = 'noreferrer';
      visual.append(img, credit);
      const content = node('div', 'product-body');
      const category = node('p', 'product-category', product.family);
      const title = node('h3', '', product.model); title.title = product.name;
      const description = node('p', 'product-description', product.description);
      const footer = node('div', 'card-footer');
      const stock = node('span', 'stock-value', `${stockFor(product)} units in sample stock`);
      const add = node('button', 'add-button', '+ Add to cart');
      add.type = 'button'; add.disabled = orderPending;
      add.setAttribute('aria-label', `Add ${product.model} to cart`);
      add.addEventListener('click', () => {
        if (orderPending) return;
        const quantity = (cart.get(product.sku) || 0) + 1;
        setQuantity(product.sku, quantity);
        announce(`${product.model} added to cart. Quantity: ${quantity}.`);
      });
      footer.append(stock, add); content.append(category, title, description, footer);
      article.append(visual, content); productGrid.append(article);
    }
  }
  function setQuantity(sku, quantity) {
    if (!Number.isSafeInteger(quantity) || quantity < 1) {
      showCartNotice('Enter a positive whole-number quantity. Use Remove to delete an item.');
      renderCart();
      return;
    }
    cart.set(sku, quantity);
    showCartNotice(''); clearOrderMessage(); renderCart();
  }
  function removeItem(sku) {
    cart.delete(sku);
    showCartNotice(''); clearOrderMessage(); renderCart();
    announce(`${sku} removed from cart.`);
  }
  function renderCart() {
    const lines = document.querySelector('#cart-lines'); lines.replaceChildren();
    let total = 0;
    for (const [sku, quantity] of cart) {
      const product = allProducts.find(item => item.sku === sku);
      total += quantity;
      const row = node('li', 'cart-item');
      const image = node('img', 'cart-thumbnail'); image.src = product.imageUrl; image.alt = '';
      const info = node('div');
      const title = node('strong', '', product.model);
      const stock = node('small', '', `${stockFor(product)} units in sample stock`);
      const controls = node('div', 'cart-controls');
      const minus = node('button', 'stepper', '-');
      minus.type = 'button'; minus.disabled = quantity === 1;
      minus.setAttribute('aria-label', `Decrease ${sku} quantity`);
      minus.addEventListener('click', () => setQuantity(sku, quantity - 1));
      const input = node('input', 'cart-qty');
      input.type = 'number'; input.min = '1'; input.step = '1'; input.required = true; input.value = String(quantity);
      input.setAttribute('aria-label', `Quantity for ${sku}`);
      input.addEventListener('change', () => setQuantity(sku, Number(input.value)));
      const plus = node('button', 'stepper', '+');
      plus.type = 'button'; plus.setAttribute('aria-label', `Increase ${sku} quantity`);
      plus.addEventListener('click', () => setQuantity(sku, quantity + 1));
      const remove = node('button', 'text-button remove-item', 'Remove');
      remove.type = 'button'; remove.setAttribute('aria-label', `Remove ${sku} from cart`);
      remove.addEventListener('click', () => removeItem(sku));
      controls.append(minus, input, plus, remove); info.append(title, stock, controls);
      row.append(image, info); lines.append(row);
    }
    document.querySelector('#cart-empty').hidden = cart.size > 0;
    document.querySelector('#cart-count').textContent = String(cart.size);
    document.querySelector('#header-cart-count').textContent = String(total);
    document.querySelector('#cart-distinct').textContent = String(cart.size);
    document.querySelector('#cart-total').textContent = `${total} ${total === 1 ? 'unit' : 'units'}`;
    document.querySelector('#submit-order').disabled = cart.size === 0 || orderPending;
    document.querySelector('#clear-cart').disabled = cart.size === 0;
  }
  function catalogError(error) {
    productGrid.replaceChildren();
    const notImplemented = error.status === 404 && allProducts.length === 0;
    const state = node('div', 'empty-state', notImplemented
      ? 'Catalog API not available (404). In the untouched starter this is expected: implement GET /api/products for Stage 1. See docs/ASSIGNMENT.md in your project. Then choose Try again.'
      : `Could not load products: ${error.message}`);
    const retry = node('button', 'retry', 'Try again'); retry.type = 'button';
    retry.addEventListener('click', () => void (allProducts.length ? loadFilteredCatalog() : loadCatalog()));
    state.append(retry); productGrid.append(state);
    document.querySelector('#result-count').textContent = notImplemented ? 'Awaiting your catalog API' : 'Catalog unavailable';
  }
  async function loadCatalog() {
    try {
      allProducts = await api('/api/products');
      const selected = familySelect.value;
      familySelect.replaceChildren(new Option('All categories', ''));
      [...new Set(allProducts.map(product => product.family))].sort().forEach(family => familySelect.add(new Option(family, family)));
      familySelect.value = selected;
      updateMetrics(); renderCart();
      if (queryInput.value.trim() || familySelect.value) await loadFilteredCatalog();
      else renderProducts(allProducts);
    } catch (error) { catalogError(error); }
    finally { productGrid.setAttribute('aria-busy', 'false'); }
  }
  async function loadFilteredCatalog() {
    searchController?.abort();
    const controller = new AbortController(); searchController = controller;
    const params = new URLSearchParams();
    if (queryInput.value.trim()) params.set('query', queryInput.value.trim());
    if (familySelect.value) params.set('family', familySelect.value);
    productGrid.setAttribute('aria-busy', 'true');
    try {
      const products = await api(`/api/products?${params}`, { signal: controller.signal });
      if (!controller.signal.aborted) renderProducts(products);
    } catch (error) {
      if (error.name !== 'AbortError') catalogError(error);
    } finally {
      if (!controller.signal.aborted) productGrid.setAttribute('aria-busy', 'false');
    }
  }
  queryInput.addEventListener('input', () => {
    clearTimeout(searchTimer);
    searchController?.abort();
    searchTimer = setTimeout(loadFilteredCatalog, 220);
  });
  familySelect.addEventListener('change', () => { clearTimeout(searchTimer); void loadFilteredCatalog(); });
  document.querySelector('#clear-cart').addEventListener('click', () => {
    cart.clear(); renderCart(); clearOrderMessage(); showCartNotice(''); announce('Shopping cart cleared.');
  });
  document.querySelector('#order-form').addEventListener('submit', async event => {
    event.preventDefault();
    if (orderPending || !cart.size) return;
    const customer = document.querySelector('#customer-name');
    if (!customer.value.trim()) {
      showCartNotice('Enter a customer name before placing the order.');
      customer.focus(); return;
    }
    if (![...document.querySelectorAll('.cart-qty')].every(input => input.reportValidity())) return;
    const items = [...cart].map(([sku, quantity]) => ({ sku, quantity }));
    orderPending = true; clearOrderMessage(); showCartNotice('');
    document.querySelector('#cart-fieldset').disabled = true;
    document.querySelectorAll('.add-button').forEach(button => { button.disabled = true; });
    const submit = document.querySelector('#submit-order'); submit.textContent = 'Placing order...';
    const message = document.querySelector('#order-message');
    try {
      const order = await api('/api/orders', { method: 'POST', body: JSON.stringify({ customerName: customer.value.trim(), items }) });
      message.classList.remove('error');
      message.textContent = `Sample order accepted.\n${JSON.stringify(order, null, 2)}`;
      cart.clear(); renderCart(); await loadCatalog();
    } catch (error) {
      message.classList.add('error');
      message.textContent = `Order not placed. ${error.message}\nYour shopping cart has been kept.`;
    } finally {
      message.hidden = false; orderPending = false;
      document.querySelector('#cart-fieldset').disabled = false;
      document.querySelectorAll('.add-button').forEach(button => { button.disabled = false; });
      submit.textContent = 'Place sample order'; renderCart();
    }
  });
  renderCart();
  void loadCatalog();
})();
