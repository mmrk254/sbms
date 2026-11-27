const state = {
  config: { backendBase: '', chatbotBase: '' },
  session: null,
  view: 'dashboard',
  authMode: 'business',
  sidebarCollapsed: loadSidebarCollapsed(),
  inventoryPanel: 'products',
  productDraft: null,
  loading: false,
  products: [],
  sales: [],
  lowStock: [],
  categories: [],
  employees: [],
  expenses: [],
  payments: [],
  cashflow: null,
  orders: [],
  subshops: [],
  messages: [],
  commissions: [],
  pendingCommissions: [],
  topBusinesses: [],
  search: '',
  category: 'All',
  cart: [],
  holds: loadHolds(),
  notice: '',
  chatbotMessages: [
    {
      role: 'bot',
      text: 'Welcome back. I can help you with sales, stock, customers, and summaries from the SBMS backend.'
    }
  ]
};

const app = document.getElementById('app');
const forceAuthScreen = new URLSearchParams(window.location.search).get('auth') === '1';

boot().catch(error => {
  console.error(error);
  app.innerHTML = renderError(error);
});

async function boot() {
  state.config = await fetchJson('/api/config');
  await loadPublicData();
  try {
    const session = await fetchJson('/api/auth/session');
    state.session = toSession(session);
    await loadData();
  } catch {
    clearCachedSession();
  }
  render();
}

function clearCachedSession() {
  localStorage.removeItem('sbms-session');
}

function loadSidebarCollapsed() {
  try {
    return localStorage.getItem('sbms-sidebar-collapsed') === '1';
  } catch {
    return false;
  }
}

function saveSidebarCollapsed(collapsed) {
  try {
    localStorage.setItem('sbms-sidebar-collapsed', collapsed ? '1' : '0');
  } catch {
    // no-op
  }
}

function saveSession(session) {
  state.session = session;
  clearCachedSession();
}

function loadHolds() {
  try {
    const raw = localStorage.getItem('sbms-holds');
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
}

function saveHolds() {
  localStorage.setItem('sbms-holds', JSON.stringify(state.holds));
}

function clearSession() {
  state.session = null;
  clearCachedSession();
  fetch('/api/logout', { method: 'POST' }).catch(() => {});
}

async function fetchJson(url, options = {}) {
  const resolvedUrl = resolveApiUrl(url);
  const headers = {
    ...(options.headers || {})
  };
  if (options.body && !(options.body instanceof URLSearchParams) && typeof options.body !== 'string' && !headers['Content-Type'] && !headers['content-type']) {
    headers['Content-Type'] = 'application/json';
  }
  const response = await fetch(resolvedUrl, {
    headers,
    ...options
  });

  const text = await response.text();
  let data;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = text;
  }

  if (!response.ok) {
    const message = typeof data === 'string' ? data : data?.error || data?.message || `Request failed (${response.status})`;
    throw new Error(message);
  }

  return data;
}

function resolveApiUrl(url) {
  if (/^https?:\/\//i.test(url)) return url;
  if (url === '/api/config') return url;
  return url;
}

function trimTrailingSlash(value) {
  return String(value || '').replace(/\/+$/, '');
}

async function loadData() {
  if (!state.session?.businessId) return;
  state.loading = true;
  render();
  const businessId = state.session.businessId;
  const [products, sales, lowStock, categories, employees, expenses, payments, cashflow, orders, subshops, messages, pendingCommissions, topBusinesses] = await Promise.all([
    fetchJson(`/api/products/business/${businessId}`).catch(() => []),
    fetchJson(`/api/sales/${businessId}`).catch(() => []),
    fetchJson(`/api/products/business/${businessId}/low-stock`).catch(() => []),
    fetchJson(`/api/products/business/${businessId}/categories`).catch(() => []),
    fetchJson(`/api/employees/business/${businessId}`).catch(() => []),
    fetchJson(`/api/expenses/business/${businessId}`).catch(() => []),
    fetchJson(`/api/payments/business/${businessId}`).catch(() => []),
    fetchJson(`/api/cashflow/business/${businessId}/all-time`).catch(() => null),
    fetchJson(`/api/orders/business/${businessId}`).catch(() => []),
    fetchJson(`/api/subshops/business/${businessId}`).catch(() => []),
    fetchJson(`/api/messages/business/${businessId}`).catch(() => []),
    fetchJson(`/api/commissions/business/${businessId}/withdrawals/pending`).catch(() => []),
    fetchJson(`/api/auth/top-businesses?limit=5`).catch(() => [])
  ]);
  state.products = Array.isArray(products) ? products : [];
  state.sales = Array.isArray(sales) ? sales : [];
  state.lowStock = Array.isArray(lowStock) ? lowStock : [];
  state.categories = ['All', ...(Array.isArray(categories) ? categories : [])];
  state.employees = Array.isArray(employees) ? employees : [];
  state.expenses = Array.isArray(expenses) ? expenses : [];
  state.payments = Array.isArray(payments) ? payments : [];
  state.cashflow = cashflow;
  state.orders = Array.isArray(orders) ? orders : [];
  state.subshops = Array.isArray(subshops) ? subshops : [];
  state.messages = Array.isArray(messages) ? messages : [];
  state.commissions = Array.isArray(pendingCommissions) ? pendingCommissions : [];
  state.pendingCommissions = Array.isArray(pendingCommissions) ? pendingCommissions : [];
  state.topBusinesses = Array.isArray(topBusinesses) ? topBusinesses : [];
  state.loading = false;
  render();
}

async function loadPublicData() {
  state.topBusinesses = await fetchJson('/api/auth/top-businesses?limit=5').catch(() => []);
}

async function performLogin(loginForm) {
  state.notice = 'Signing in...';
  render();
  const form = new FormData(loginForm);
  const email = String(form.get('email') || '').trim();
  const password = String(form.get('password') || '').trim();
  const response = await fetchJson('/api/auth/login', {
    method: 'POST',
    body: new URLSearchParams({ email, password }),
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded; charset=utf-8'
    }
  });
  saveSession(toSession(response));
  state.notice = 'Login successful.';
  await loadData();
  render();
}

async function performSubshopLogin(subshopForm) {
  state.notice = 'Signing in to subshop...';
  render();
  const form = new FormData(subshopForm);
  const businessId = String(form.get('businessId') || '').trim();
  const businessName = String(form.get('businessName') || '').trim();
  const ownerEmail = String(form.get('ownerEmail') || '').trim();
  const email = String(form.get('email') || '').trim();
  const password = String(form.get('password') || '').trim();
  const response = await fetchJson('/api/subshops/login', {
    method: 'POST',
    body: JSON.stringify({
      businessId: businessId ? Number(businessId) : null,
      businessName,
      ownerEmail,
      email,
      password
    })
  });
  const business = await fetchJson(`/api/auth/session`);
  if (business.id !== response.businessId) throw new Error('Subshop session could not be verified');
  saveSession({
    ...toSession(business),
    employeeId: response.employeeId,
    employeeName: response.employeeName,
    employeeEmail: response.employeeEmail,
    employeeStatus: response.employeeStatus,
    subshopMode: true
  });
  state.notice = 'Subshop login successful.';
  await loadData();
  render();
}

async function performRegister(registerForm) {
  state.notice = 'Creating account...';
  render();
  const form = new FormData(registerForm);
  const payload = {
    businessName: form.get('businessName'),
    ownerName: form.get('ownerName'),
    email: form.get('email'),
    phone: form.get('phone'),
    businessCategory: form.get('businessCategory'),
    location: form.get('location'),
    passwordHash: form.get('password')
  };
  const response = await fetchJson('/api/auth/register', {
    method: 'POST',
    body: JSON.stringify(payload)
  });
  saveSession(toSession(response));
  state.notice = 'Account created successfully.';
  await loadData();
  render();
}

function setView(view) {
  state.view = view;
  render();
}

function iconOverride(name) {
  const map = {
    dashboard: '▣',
    pos: '⌖',
    inventory: '▤',
    sales: '⇄',
    chatbot: '✦',
    logout: '⟲',
    add: '+',
    search: '⌕',
    cart: '◫',
    money: '₵',
    stock: '▢',
    user: '◉',
    lock: '⌧'
  };
  return map[name] || '•';
}

function render() {
  if (forceAuthScreen || !state.session?.businessId) {
    app.innerHTML = renderAuth();
    bindAuth();
    return;
  }

  app.innerHTML = `
    <div class="shell ${state.sidebarCollapsed ? 'sidebar-collapsed' : ''}">
      <aside class="sidebar">
        <div class="brand">
          <div class="brand-mark">${icon('dashboard')}</div>
          <div class="brand-copy">
            <div>SBMS ERP</div>
            <div style="font-size:12px; opacity:.8;">Business operations suite</div>
          </div>
          <button class="btn btn-ghost sidebar-toggle" data-action="toggle-sidebar" type="button">${icon('search')}</button>
        </div>
        <div class="panel">
          <div style="font-size:12px; opacity:.75;">Business</div>
          <div style="font-size:20px; font-weight:900; margin-top:6px;">${escapeHtml(state.session.businessName || 'SBMS')}</div>
          <div class="footer-note">${escapeHtml(state.session.location || 'Managed from your existing backend')}</div>
        </div>
        <div class="nav">
          ${navButton('dashboard', 'Dashboard')}
          ${navButton('products', 'Products')}
          ${navButton('inventory', 'Inventory')}
          ${navButton('sales', 'Sales')}
          ${navButton('employees', 'Employees')}
          ${navButton('expenses', 'Expenses')}
          ${navButton('payments', 'Payments')}
          ${navButton('orders', 'Orders')}
          ${navButton('subshops', 'Subshops')}
          ${navButton('messages', 'Messages')}
          ${navButton('commissions', 'Commissions')}
          ${navButton('notifications', 'Notifications')}
          ${navButton('reports', 'Reports')}
          ${navButton('chatbot', 'Chatbot')}
          ${navButton('settings', 'Settings')}
          ${navButton('logout', 'Sign out')}
        </div>
        <div class="footer-note">Backend connected</div>
      </aside>
      <main class="main">
        ${state.notice ? `<div class="card" style="margin-bottom:18px; border-left:6px solid var(--primary);">${escapeHtml(state.notice)}</div>` : ''}
        ${renderMain()}
      </main>
    </div>
  `;

  bindApp();
}

function navButton(view, label) {
  const active = state.view === view ? 'active' : '';
  return `<button class="${active}" data-view="${view}" aria-label="${escapeHtml(label)}">${icon(view)} <span>${label}</span></button>`;
}

function renderMain() {
  const businessName = state.session.businessName || 'SBMS';
  const todaySales = state.sales.filter(item => isToday(item.timestampMillis || item.createdAt)).reduce((sum, item) => sum + Number(item.amountPaidKes || 0), 0);
  const totalSales = state.sales.reduce((sum, item) => sum + Number(item.amountPaidKes || 0), 0);
  const lowStockCount = state.lowStock.length || state.products.filter(item => Number(item.stock || 0) <= Number(item.lowStockPoint || 0)).length;
  const stockValue = state.products.reduce((sum, item) => sum + Number(item.price || 0) * Number(item.stock || 0), 0);

  const sections = {
    dashboard: `
      ${renderTopbar(`${businessName} Dashboard`, 'Live ERP overview with the app-inspired blue and violet visual system.') }
      <div class="grid cards-4">
        ${metricCard('Today Sales', formatMoney(todaySales), 'gradient-a', 'money')}
        ${metricCard('Total Sales', formatMoney(totalSales), 'gradient-b', 'money')}
        ${metricCard('Low Stock', String(lowStockCount), 'gradient-c', 'stock')}
        ${metricCard('Stock Value', formatMoney(stockValue), 'gradient-d', 'stock')}
      </div>
      <div class="split" style="margin-top:18px;">
        <div class="card">
          <div class="toolbar" style="justify-content:space-between;">
            <div>
              <h3>Sales trend</h3>
              <p class="muted">Recent sales distribution from the backend.</p>
            </div>
            <span class="pill">${state.sales.length} records</span>
          </div>
          <div style="margin-top:16px;">${renderMiniChart(state.sales)}</div>
        </div>
        <div class="card">
          <h3>Low stock</h3>
          <p class="muted">Items that need attention now.</p>
          <div class="grid" style="margin-top:14px;">
            ${renderLowStockPreview()}
          </div>
        </div>
      </div>
      <div class="grid cards-2" style="margin-top:18px;">
        <div class="card">
          <h3>Recent sales</h3>
          <div style="overflow:auto; margin-top:10px;">
            ${renderSalesTable(state.sales.slice(0, 8))}
          </div>
        </div>
        <div class="card">
          <h3>Quick actions</h3>
          <p class="muted">Fast paths for the most used screens.</p>
          <div class="grid" style="margin-top:14px;">
            ${quickAction('Open Inventory Workspace', 'inventory')}
            ${quickAction('Review products', 'inventory')}
            ${quickAction('Ask chatbot', 'chatbot')}
          </div>
        </div>
      </div>
      <div class="card" style="margin-top:18px;">
        <div class="toolbar" style="justify-content:space-between;">
          <div>
            <h3>Top businesses</h3>
            <p class="muted">Live records from the SBMS database.</p>
          </div>
          <span class="pill">${state.topBusinesses.length} businesses</span>
        </div>
        <div class="grid cards-2" style="margin-top:16px;">
          ${state.topBusinesses.map(business => `
            <div class="spot" style="border-radius:20px; padding:16px; background:#f8faff; border:1px solid var(--border);">
              <div class="cart-row">
                <strong>${escapeHtml(business.businessName || 'Business')}</strong>
                <span class="tag success">${formatMoney(business.totalSales || 0)}</span>
              </div>
              <div class="muted">${escapeHtml(business.ownerName || '—')} · ${escapeHtml(business.businessCategory || '—')}</div>
            </div>
          `).join('')}
        </div>
      </div>
    `,
    products: `
      ${renderTopbar(`${businessName} Products`, 'Products pulled from the existing SBMS database.') }
      <div class="grid cards-3">
        ${metricCard('Products', String(state.products.length), 'gradient-a', 'stock')}
        ${metricCard('Low stock', String(lowStockCount), 'gradient-c', 'stock')}
        ${metricCard('Categories', String(Math.max(0, state.categories.length - 1)), 'gradient-b', 'stock')}
      </div>
      <div class="card" style="margin-top:18px;">
        <div class="toolbar" style="justify-content:space-between;">
          <input class="input" id="inventorySearch" placeholder="Search products" value="${escapeHtml(state.search)}" style="max-width:340px;" />
          <button class="btn btn-ghost" data-action="refresh-products">${icon('search')} Refresh</button>
        </div>
        <div style="overflow:auto; margin-top:16px;">
          ${renderInventoryTable(filteredProducts())}
        </div>
      </div>
    `,
    inventory: `
      ${renderTopbar(`${businessName} Inventory`, 'Products, stock status, and low-stock visibility that mirrors the mobile app feel.') }
      <div class="grid cards-3">
        ${metricCard('Items', String(state.products.length), 'gradient-a', 'stock')}
        ${metricCard('Low stock', String(lowStockCount), 'gradient-c', 'stock')}
        ${metricCard('Categories', String(Math.max(0, state.categories.length - 1)), 'gradient-b', 'stock')}
      </div>
      <div class="card" style="margin-top:18px;">
        <div class="toolbar" style="justify-content:space-between;">
          <div class="pill-row">
            <button class="pill ${state.inventoryPanel === 'products' ? 'active' : ''}" data-panel="products">Products</button>
            <button class="pill ${state.inventoryPanel === 'pos' ? 'active' : ''}" data-panel="pos">POS</button>
          </div>
          <div class="pill-row">
            <button class="pill" data-action="new-product" type="button">Add product</button>
            <button class="pill" data-action="refresh-products" type="button">${icon('search')} Refresh</button>
          </div>
        </div>
        ${state.inventoryPanel === 'products' ? `
          ${renderProductEditor()}
          <div class="toolbar" style="margin-top:16px;">
            <input class="input" id="inventorySearch" placeholder="Search inventory" value="${escapeHtml(state.search)}" style="max-width:340px;" />
          </div>
          <div style="overflow:auto; margin-top:16px;">
            ${renderInventoryTable(filteredProducts())}
          </div>
        ` : `
          <div class="pos-layout" style="margin-top:16px;">
            <div class="card" style="box-shadow:none; border:1px solid var(--border);">
              <div class="toolbar">
                <input class="input" id="searchInput" placeholder="Search products" value="${escapeHtml(state.search)}" style="flex:1; min-width:220px;" />
                <select class="select" id="categorySelect" style="width:220px;">
                  ${state.categories.map(category => `<option ${category === state.category ? 'selected' : ''}>${escapeHtml(category)}</option>`).join('')}
                </select>
              </div>
              <div class="product-grid" style="margin-top:16px;">
                ${filteredProducts().map(product => productCard(product)).join('') || emptyState('No products found')}
              </div>
            </div>
            <div class="card" style="box-shadow:none; border:1px solid var(--border);">
              <div class="toolbar" style="justify-content:space-between;">
                <div>
                  <h3>Current cart</h3>
                  <p class="muted">Checkout will push a sale to the backend.</p>
                </div>
                <span class="pill">${state.cart.length} items</span>
              </div>
              <div style="margin-top:12px;">${renderCart()}</div>
              <div style="margin-top:16px;">
                <div class="toolbar" style="justify-content:space-between;">
                  <h4 style="margin:0;">Held orders</h4>
                  <span class="pill">${state.holds.length}</span>
                </div>
                <div style="margin-top:10px;">${renderHolds()}</div>
              </div>
            </div>
          </div>
        `}
      </div>
    `,
    sales: `
      ${renderTopbar(`${businessName} Sales`, 'Sales history with totals, payment method, and receipt details.') }
      <div class="card">
        <div class="toolbar" style="justify-content:space-between;">
          <div class="pill-row">
            <span class="pill">Today: ${formatMoney(state.sales.filter(item => isToday(item.timestampMillis || item.createdAt)).reduce((sum, item) => sum + Number(item.amountPaidKes || 0), 0))}</span>
            <span class="pill">All time: ${formatMoney(totalSales)}</span>
          </div>
          <button class="btn btn-ghost" data-action="refresh-sales">${icon('search')} Refresh</button>
        </div>
        <div style="overflow:auto; margin-top:16px;">
          ${renderSalesTable(state.sales)}
        </div>
      </div>
    `,
    employees: `
      ${renderTopbar(`${businessName} Employees`, 'Staff records synced from the SBMS backend.') }
      <div class="grid cards-3">
        ${metricCard('Employees', String(state.employees.length), 'gradient-a', 'user')}
        ${metricCard('Active', String(state.employees.filter(item => String(item.status || '').toLowerCase() === 'active').length), 'gradient-b', 'user')}
        ${metricCard('Payroll', formatMoney(state.employees.reduce((sum, item) => sum + Number(item.salary || 0), 0)), 'gradient-d', 'money')}
      </div>
      <div class="card" style="margin-top:18px;">
        ${renderTable(
          ['Full name', 'Position', 'Phone', 'Salary', 'Status'],
          state.employees.map(employee => [
            employee.fullName || '—',
            employee.position || '—',
            employee.phone || '—',
            formatMoney(employee.salary || 0),
            badge(employee.status || 'unknown')
          ])
        )}
      </div>
    `,
    expenses: `
      ${renderTopbar(`${businessName} Expenses`, 'Expense records and cash outflows from the SBMS backend.') }
      <div class="grid cards-3">
        ${metricCard('Expenses', String(state.expenses.length), 'gradient-c', 'money')}
        ${metricCard('Categories', String(Math.max(0, new Set(state.expenses.map(item => item.category).filter(Boolean)).size)), 'gradient-a', 'money')}
        ${metricCard('Total', formatMoney(state.expenses.reduce((sum, item) => sum + Number(item.amount || 0), 0)), 'gradient-d', 'money')}
      </div>
      <div class="card" style="margin-top:18px;">
        ${renderTable(
          ['Category', 'Description', 'Amount', 'Date'],
          state.expenses.map(expense => [
            expense.category || '—',
            expense.description || '—',
            formatMoney(expense.amount || 0),
            formatDate(expense.expenseDate || expense.createdAt)
          ])
        )}
      </div>
    `,
    payments: `
      ${renderTopbar(`${businessName} Payments`, 'Recorded payments linked to sales and customer records.') }
      <div class="grid cards-3">
        ${metricCard('Payments', String(state.payments.length), 'gradient-b', 'money')}
        ${metricCard('Total', formatMoney(state.payments.reduce((sum, item) => sum + Number(item.amount || 0), 0)), 'gradient-d', 'money')}
        ${metricCard('Methods', String(Math.max(0, new Set(state.payments.map(item => item.paymentMethod).filter(Boolean)).size)), 'gradient-a', 'stock')}
      </div>
      <div class="card" style="margin-top:18px;">
        ${renderTable(
          ['Customer', 'Method', 'Amount', 'Reference'],
          state.payments.map(payment => [
            payment.customerName || '—',
            payment.paymentMethod || '—',
            formatMoney(payment.amount || 0),
            payment.referenceNumber || '—'
          ])
        )}
      </div>
    `,
    orders: `
      ${renderTopbar(`${businessName} Customer Orders`, 'Orders placed through the existing SBMS order flow.') }
      <div class="grid cards-3">
        ${metricCard('Orders', String(state.orders.length), 'gradient-a', 'cart')}
        ${metricCard('Pending', String(state.orders.filter(item => !String(item.orderStatus || '').match(/completed|delivered/i)).length), 'gradient-c', 'cart')}
        ${metricCard('Completed', String(state.orders.filter(item => String(item.orderStatus || '').match(/completed|delivered/i)).length), 'gradient-b', 'cart')}
      </div>
      <div class="card" style="margin-top:18px;">
        ${renderTable(
          ['Customer', 'Phone', 'Status', 'Payment', 'Items'],
          state.orders.map(order => [
            order.customerName || '—',
            order.customerPhone || '—',
            badge(order.orderStatus || 'unknown'),
            order.paymentStatus || '—',
            Array.isArray(order.items) ? String(order.items.length) : '—'
          ])
        )}
      </div>
    `,
    subshops: `
      ${renderTopbar(`${businessName} Subshops`, 'Subshop accounts and branch-level records from the same database.') }
      <div class="grid cards-3">
        ${metricCard('Subshops', String(state.subshops.length), 'gradient-a', 'stock')}
        ${metricCard('Active', String(state.subshops.filter(item => String(item.status || '').toLowerCase() === 'active').length), 'gradient-b', 'stock')}
        ${metricCard('Messages', String(state.messages.length), 'gradient-d', 'money')}
      </div>
      <div class="card" style="margin-top:18px;">
        ${renderTable(
          ['Employee', 'Email', 'Status', 'Location'],
          state.subshops.map(account => [
            account.employeeName || account.businessName || account.name || '—',
            account.email || '—',
            badge(account.employeeStatus || account.status || 'active'),
            account.shopLocation || account.location || '—'
          ])
        )}
      </div>
    `,
    messages: `
      ${renderTopbar(`${businessName} Messages`, 'Owner and subshop messages synced from the existing message table.') }
      <div class="grid cards-3">
        ${metricCard('Messages', String(state.messages.length), 'gradient-d', 'money')}
        ${metricCard('Unread', String(state.messages.filter(item => !item.readByOwner).length), 'gradient-c', 'money')}
        ${metricCard('Employee unread', String(state.messages.filter(item => !item.readByEmployee).length), 'gradient-b', 'money')}
      </div>
      <div class="card" style="margin-top:18px;">
        ${renderTable(
          ['Sender', 'Role', 'Type', 'Message', 'Read'],
          state.messages.slice(0, 30).map(message => [
            message.senderName || '—',
            message.senderRole || '—',
            message.messageType || '—',
            message.messageText || '—',
            badge(message.readByOwner ? 'read' : 'unread')
          ])
        )}
      </div>
    `,
    commissions: `
      ${renderTopbar(`${businessName} Commissions`, 'Commission withdrawals and payout tracking.') }
      <div class="grid cards-3">
        ${metricCard('Pending', String(state.pendingCommissions.length), 'gradient-c', 'money')}
        ${metricCard('Withdrawals', String(state.commissions.length), 'gradient-a', 'money')}
        ${metricCard('Payout total', formatMoney(state.pendingCommissions.reduce((sum, item) => sum + Number(item.amount || 0), 0)), 'gradient-d', 'money')}
      </div>
      <div class="card" style="margin-top:18px;">
        ${renderTable(
          ['Employee', 'Amount', 'Year', 'Month', 'Status'],
          state.pendingCommissions.map(withdrawal => [
            withdrawal.employeeId || '—',
            formatMoney(withdrawal.amount || 0),
            withdrawal.yearValue || '—',
            withdrawal.monthValue || '—',
            badge(withdrawal.status || 'pending')
          ])
        )}
      </div>
    `,
    notifications: `
      ${renderTopbar(`${businessName} Notifications`, 'Recent alerts from sales, stock, messages, and orders.') }
      <div class="grid cards-2">
        <div class="card">
          <h3>Low stock alerts</h3>
          ${renderLowStockPreview()}
        </div>
        <div class="card">
          <h3>Message alerts</h3>
          ${state.messages.length ? renderTable(
            ['Sender', 'Message'],
            state.messages.slice(0, 8).map(message => [
              message.senderName || '—',
              message.messageText || '—'
            ])
          ) : '<div class="muted">No messages yet.</div>'}
        </div>
      </div>
    `,
    reports: `
      ${renderTopbar(`${businessName} Reports`, 'High-level cashflow and performance summary.') }
      <div class="grid cards-4">
        ${metricCard('Cashflow', formatMoney(state.cashflow?.cashflow || 0), 'gradient-d', 'money')}
        ${metricCard('Sales', formatMoney(state.cashflow?.totalSales || totalSales), 'gradient-b', 'money')}
        ${metricCard('Expenses', formatMoney(state.cashflow?.totalExpenses || state.expenses.reduce((sum, item) => sum + Number(item.amount || 0), 0)), 'gradient-c', 'money')}
        ${metricCard('Positive', String(Boolean(state.cashflow?.isPositive ?? true) ? 'Yes' : 'No'), 'gradient-a', 'stock')}
      </div>
      <div class="card" style="margin-top:18px;">
        <h3 style="margin-top:0;">All-time cashflow</h3>
        <p class="muted">Pulled from the existing backend and database.</p>
        <div class="grid cards-2" style="margin-top:16px;">
          <div class="spot" style="border-radius:20px; padding:16px; background:#f8faff; border:1px solid var(--border);">
            <strong>Sales</strong>
            <div class="value" style="font-size:26px;">${formatMoney(state.cashflow?.totalSales || totalSales)}</div>
          </div>
          <div class="spot" style="border-radius:20px; padding:16px; background:#f8faff; border:1px solid var(--border);">
            <strong>Expenses</strong>
            <div class="value" style="font-size:26px;">${formatMoney(state.cashflow?.totalExpenses || state.expenses.reduce((sum, item) => sum + Number(item.amount || 0), 0))}</div>
          </div>
        </div>
      </div>
    `,
    settings: `
      ${renderTopbar(`${businessName} Settings`, 'Business profile pulled from the current SBMS session.') }
      <div class="grid cards-2">
        <div class="card">
          <h3>Business profile</h3>
          ${renderTable(
            ['Field', 'Value'],
            [
              ['Business name', state.session.businessName || '—'],
              ['Owner', state.session.ownerName || '—'],
              ['Email', state.session.email || '—'],
              ['Phone', state.session.phone || '—'],
              ['Category', state.session.businessCategory || '—'],
              ['Location', state.session.location || '—']
            ]
          )}
        </div>
        <div class="card">
          <h3>Session</h3>
          <p class="muted">This ERP uses the existing backend and chatbot data, so changes made in the mobile app remain visible here.</p>
          <div class="grid" style="margin-top:14px;">
            <button class="btn btn-ghost" data-action="refresh-products">${icon('search')} Refresh data</button>
            <button class="btn btn-dark" data-view="dashboard">${icon('dashboard')} Return to dashboard</button>
          </div>
        </div>
      </div>
    `,
    chatbot: `
      ${renderTopbar(`${businessName} Chatbot`, 'Assistant connected to your existing chatbot endpoint through the proxy.') }
      <div class="card chat">
        <div class="chat-log" id="chatLog">
          ${state.chatbotMessages.map(renderBubble).join('')}
        </div>
        <div class="toolbar">
          <input class="input" id="chatInput" placeholder="Ask about sales, stock, cashflow, or top items" style="flex:1;" />
          <button class="btn btn-primary" data-action="send-chat">${icon('add')} Send</button>
        </div>
        <p class="muted">Chatbot connected</p>
      </div>
    `
  };

  return sections[state.view] || sections.dashboard;
}

function renderTopbar(title, description) {
  return `
    <div class="topbar">
      <div class="title">
        <h1>${escapeHtml(title)}</h1>
        <p>${escapeHtml(description)}</p>
      </div>
      <div class="pill-row">
        <span class="pill">${escapeHtml(state.session.ownerName || 'Owner')}</span>
        <span class="pill">${escapeHtml(state.session.businessCategory || 'Business')}</span>
        <span class="pill">${escapeHtml(state.session.phone || 'Phone not set')}</span>
      </div>
    </div>
  `;
}

function renderTable(headers, rows) {
  return `
    <table class="table">
      <thead>
        <tr>${headers.map(header => `<th>${escapeHtml(header)}</th>`).join('')}</tr>
      </thead>
      <tbody>
        ${rows.map(row => `
          <tr>${row.map(cell => `<td>${cell}</td>`).join('')}</tr>
        `).join('')}
      </tbody>
    </table>
  `;
}

function badge(value) {
  const normalized = String(value || '').toLowerCase();
  const tone = normalized === 'active' ? 'success' : normalized === 'inactive' ? 'danger' : 'warning';
  return `<span class="tag ${tone}">${escapeHtml(value)}</span>`;
}

function metricCard(label, value, gradientClass, iconName) {
  return `
    <div class="card metric">
      <div>
        <div class="muted">${escapeHtml(label)}</div>
        <div class="value">${escapeHtml(value)}</div>
      </div>
      <div class="icon ${gradientClass}">${icon(iconName)}</div>
    </div>
  `;
}

function emptyState(message) {
  return `
    <div class="card" style="grid-column:1 / -1; box-shadow:none; border-style:dashed; text-align:center; padding:28px;">
      <div class="muted">${escapeHtml(message)}</div>
    </div>
  `;
}

function quickAction(label, view) {
  return `<button class="btn btn-dark" data-view="${view}" aria-label="${escapeHtml(label)}" style="justify-content:flex-start;">${icon(view)} ${escapeHtml(label)}</button>`;
}

function renderMiniChart(sales) {
  const values = sales.slice(-7).map(item => Number(item.amountPaidKes || 0));
  const max = Math.max(1, ...values);
  const bars = values.map(value => {
    const height = Math.max(8, Math.round((value / max) * 160));
    return `<div style="display:grid; gap:8px; justify-items:center; align-items:end;">
      <div style="width:100%; min-width:26px; height:${height}px; border-radius:14px 14px 6px 6px; background:linear-gradient(180deg, #3651ff, #8f67ff);"></div>
      <span class="muted" style="font-size:12px;">${formatCompact(value)}</span>
    </div>`;
  }).join('');
  return `<div style="display:grid; grid-template-columns: repeat(${Math.max(1, values.length)}, minmax(0, 1fr)); gap:14px; align-items:end; min-height:220px;">${bars || '<div class="muted">No sales yet</div>'}</div>`;
}

function renderLowStockPreview() {
  const items = (state.lowStock.length ? state.lowStock : state.products.filter(item => Number(item.stock || 0) <= Number(item.lowStockPoint || 0))).slice(0, 5);
  if (!items.length) return `<div class="muted">No low-stock alerts.</div>`;
  return items.map(item => `
    <div class="spot" style="border-radius:18px; padding:14px; background:#f8faff; border:1px solid var(--border);">
      <div class="cart-row">
        <strong>${escapeHtml(item.name || 'Product')}</strong>
        <span class="tag warning">${item.stock ?? 0} left</span>
      </div>
      <div class="muted">${escapeHtml(item.category || 'Uncategorized')} · KES ${Number(item.price || 0).toFixed(2)}</div>
    </div>
  `).join('');
}

function productCard(product) {
  const low = Number(product.stock || 0) <= Number(product.lowStockPoint || 0);
  return `
    <div class="product-card">
      <div class="cart-row">
        <span class="tag ${low ? 'warning' : 'success'}">${low ? 'Low stock' : 'Ready'}</span>
        <span class="muted">#${product.id || '—'}</span>
      </div>
      <strong>${escapeHtml(product.name || 'Product')}</strong>
      <div class="muted">${escapeHtml(product.category || 'Uncategorized')}</div>
      <div class="cart-row" style="margin-top:12px;">
        <div>
          <div style="font-size:18px; font-weight:900;">${formatMoney(Number(product.price || 0))}</div>
          <div class="muted">Stock: ${Number(product.stock || 0)}</div>
        </div>
        <button class="btn btn-primary" data-action="add-to-cart" data-product-id="${product.id}">${icon('add')} Add</button>
      </div>
    </div>
  `;
}

function renderCart() {
  if (!state.cart.length) {
    return `
      <div class="muted">Cart is empty. Select products from the POS grid.</div>
      <div class="grid" style="margin-top:14px;">
        <button class="btn btn-ghost" data-action="load-last-hold">Restore last held order</button>
      </div>
    `;
  }

  const total = state.cart.reduce((sum, item) => sum + item.price * item.quantity, 0);
  return `
    <div>
      ${state.cart.map(item => `
        <div class="cart-item">
          <div class="cart-row">
            <div>
              <strong>${escapeHtml(item.name)}</strong>
              <div class="muted">${escapeHtml(item.category || 'Uncategorized')}</div>
            </div>
            <button class="btn btn-danger" data-action="remove-cart-item" data-product-id="${item.id}">Remove</button>
          </div>
          <div class="cart-row">
            <div class="qty">
              <button data-action="decrease-qty" data-product-id="${item.id}">−</button>
              <strong>${item.quantity}</strong>
              <button data-action="increase-qty" data-product-id="${item.id}">+</button>
            </div>
            <div style="font-weight:900;">${formatMoney(item.price * item.quantity)}</div>
          </div>
        </div>
      `).join('')}
      <div class="cart-row" style="margin-top:14px;">
        <strong>Total</strong>
        <strong>${formatMoney(total)}</strong>
      </div>
      <div class="grid" style="margin-top:14px;">
        <input id="customerName" class="input" placeholder="Customer name" />
        <select id="paymentMethod" class="select">
          <option>Cash</option>
          <option>M-Pesa</option>
          <option>Card</option>
        </select>
        <input id="referenceNumber" class="input" placeholder="Reference number" />
        <button class="btn btn-primary" data-action="checkout">Complete sale</button>
        <button class="btn btn-ghost" data-action="hold-cart">Hold order</button>
        <button class="btn btn-ghost" data-action="clear-cart">Clear cart</button>
      </div>
    </div>
  `;
}

function renderHolds() {
  if (!state.holds.length) {
    return `<div class="muted">No held orders yet.</div>`;
  }

  return state.holds.slice().reverse().map((hold, index) => `
    <div class="spot" style="border-radius:18px; padding:14px; background:#f8faff; border:1px solid var(--border); margin-bottom:10px;">
      <div class="cart-row">
        <div>
          <strong>${escapeHtml(hold.label || `Held order ${state.holds.length - index}`)}</strong>
          <div class="muted">${hold.items.length} item(s) · ${formatDate(hold.createdAt)}</div>
        </div>
        <button class="btn btn-dark" data-action="restore-hold" data-hold-index="${state.holds.length - 1 - index}">Restore</button>
      </div>
    </div>
  `).join('');
}

function renderInventoryTable(items) {
  return `
    <table class="table">
      <thead>
        <tr>
          <th>Product</th>
          <th>Category</th>
          <th>Price</th>
          <th>Stock</th>
          <th>Status</th>
          <th>Actions</th>
        </tr>
      </thead>
      <tbody>
        ${items.map(item => {
          const low = Number(item.stock || 0) <= Number(item.lowStockPoint || 0);
          return `
            <tr>
              <td>
                <strong>${escapeHtml(item.name || 'Product')}</strong><br />
                <span class="muted">${escapeHtml(item.description || '')}</span>
              </td>
              <td>${escapeHtml(item.category || 'Uncategorized')}</td>
              <td>${formatMoney(Number(item.price || 0))}</td>
              <td>${Number(item.stock || 0)} / ${Number(item.lowStockPoint || 0)}</td>
              <td><span class="tag ${low ? 'warning' : 'success'}">${low ? 'Low' : 'Healthy'}</span></td>
              <td>
                <div class="table-actions">
                  <button class="btn btn-ghost" data-action="edit-product" data-product-id="${item.id}" type="button">${icon('search')} Edit</button>
                  <button class="btn btn-danger" data-action="delete-product" data-product-id="${item.id}" type="button">${icon('logout')} Delete</button>
                </div>
              </td>
            </tr>
          `;
        }).join('')}
      </tbody>
    </table>
  `;
}

function productDraftDefaults(product = null) {
  return {
    id: product?.id || null,
    name: product?.name || '',
    stock: product?.stock ?? 0,
    lowStockPoint: product?.lowStockPoint ?? 0,
    price: product?.price ?? '',
    category: product?.category || '',
    imagePath: product?.imagePath || '',
    description: product?.description || ''
  };
}

function setProductDraft(product = null) {
  state.productDraft = product ? productDraftDefaults(product) : null;
  render();
}

function renderProductEditor() {
  const draft = state.productDraft || productDraftDefaults();
  const title = draft.id ? 'Edit product' : 'Add product';
  const buttonLabel = draft.id ? 'Update product' : 'Save product';
  return `
    <div class="card" style="margin-top:18px;">
      <div class="toolbar" style="justify-content:space-between; margin-bottom:14px;">
        <div>
          <h3>${title}</h3>
          <p class="muted">Create or update stock items from the same backend.</p>
        </div>
        <div class="pill-row">
          <button class="pill" data-action="clear-product-form" type="button">Clear</button>
        </div>
      </div>
      <form id="productForm" class="form-grid">
        <div class="grid cards-2">
          <input class="input" name="name" placeholder="Product name" value="${escapeHtml(draft.name)}" required />
          <input class="input" name="category" placeholder="Category" value="${escapeHtml(draft.category)}" required />
        </div>
        <div class="grid cards-3">
          <input class="input" name="stock" type="number" min="0" placeholder="Stock" value="${escapeHtml(String(draft.stock))}" required />
          <input class="input" name="lowStockPoint" type="number" min="0" placeholder="Low stock point" value="${escapeHtml(String(draft.lowStockPoint))}" required />
          <input class="input" name="price" type="number" min="0" step="0.01" placeholder="Price" value="${escapeHtml(String(draft.price))}" required />
        </div>
        <input class="input" name="imagePath" placeholder="Image path" value="${escapeHtml(draft.imagePath)}" />
        <textarea class="textarea" name="description" rows="3" placeholder="Description">${escapeHtml(draft.description)}</textarea>
        <div class="toolbar" style="justify-content:flex-end;">
          <button class="btn btn-primary" data-action="save-product" type="button">${icon('add')} ${buttonLabel}</button>
        </div>
      </form>
    </div>
  `;
}

async function saveProduct() {
  const form = document.getElementById('productForm');
  if (!form) return;
  const businessId = state.session.businessId;
  const body = new FormData(form);
  const payload = {
    name: String(body.get('name') || '').trim(),
    stock: Number(body.get('stock') || 0),
    lowStockPoint: Number(body.get('lowStockPoint') || 0),
    price: Number(body.get('price') || 0),
    category: String(body.get('category') || '').trim(),
    imagePath: String(body.get('imagePath') || '').trim(),
    description: String(body.get('description') || '').trim()
  };
  const isUpdate = Boolean(state.productDraft?.id);
  const url = isUpdate
    ? `/api/products/${state.productDraft.id}/business/${businessId}`
    : `/api/products/business/${businessId}`;

  await fetchJson(url, {
    method: isUpdate ? 'PUT' : 'POST',
    body: JSON.stringify(payload)
  });

  state.notice = isUpdate ? 'Product updated.' : 'Product added.';
  state.productDraft = null;
  await loadData();
  render();
}

async function deleteProduct(productId) {
  if (!confirm('Delete this product?')) return;
  const businessId = state.session.businessId;
  await fetchJson(`/api/products/${productId}/business/${businessId}`, { method: 'DELETE' });
  if (state.productDraft?.id && String(state.productDraft.id) === String(productId)) {
    state.productDraft = null;
  }
  state.notice = 'Product deleted.';
  await loadData();
  render();
}

function renderSalesTable(items) {
  if (!items.length) return `<div class="muted">No sales yet.</div>`;
  return `
    <table class="table">
      <thead>
        <tr>
          <th>Sale</th>
          <th>Customer</th>
          <th>Method</th>
          <th>Qty</th>
          <th>Total</th>
        </tr>
      </thead>
      <tbody>
        ${items.map(item => `
          <tr>
            <td>
              <strong>#${item.id ?? '—'}</strong><br />
              <span class="muted">${formatDate(item.timestampMillis || item.createdAt)}</span>
            </td>
            <td>${escapeHtml(item.customerName || 'Walk-in')}</td>
            <td>${escapeHtml(item.paymentMethod || 'Cash')}</td>
            <td>${item.quantity ?? 1}</td>
            <td>${formatMoney(Number(item.amountPaidKes || 0))}</td>
          </tr>
        `).join('')}
      </tbody>
    </table>
  `;
}

function renderBubble(message) {
  return `<div class="bubble ${message.role}">${escapeHtml(message.text)}</div>`;
}

function filteredProducts() {
  const search = state.search.trim().toLowerCase();
  return state.products.filter(product => {
    const matchesSearch = !search || [product.name, product.category, product.description]
      .filter(Boolean)
      .join(' ')
      .toLowerCase()
      .includes(search);
    const matchesCategory = state.category === 'All' || product.category === state.category;
    return matchesSearch && matchesCategory;
  });
}

function addToCart(productId) {
  const product = state.products.find(item => String(item.id) === String(productId));
  if (!product) return;
  const existing = state.cart.find(item => String(item.id) === String(productId));
  if (existing) {
    existing.quantity += 1;
  } else {
    state.cart.push({
      id: product.id,
      name: product.name,
      category: product.category,
      price: Number(product.price || 0),
      stock: Number(product.stock || 0),
      quantity: 1
    });
  }
  render();
}

function updateQty(productId, delta) {
  const item = state.cart.find(entry => String(entry.id) === String(productId));
  if (!item) return;
  item.quantity += delta;
  if (item.quantity <= 0) {
    state.cart = state.cart.filter(entry => String(entry.id) !== String(productId));
  }
  render();
}

function removeCartItem(productId) {
  state.cart = state.cart.filter(entry => String(entry.id) !== String(productId));
  render();
}

function clearCart() {
  state.cart = [];
  render();
}

async function checkout() {
  if (!state.cart.length) return;
  const customerName = valueById('customerName') || 'Walk-in';
  const paymentMethod = valueById('paymentMethod') || 'Cash';
  const referenceNumber = valueById('referenceNumber') || '';
  const businessId = state.session.businessId;
  const createdSales = [];

  for (const item of state.cart) {
    const payload = {
      businessId,
      productId: item.id,
      employeeId: state.session.employeeId || null,
      customerName,
      paymentMethod,
      referenceNumber,
      quantity: item.quantity,
      amountPaidKes: item.price * item.quantity,
      category: item.category || 'Retail',
      receiptUriString: ''
    };
    const sale = await fetchJson('/api/sales', {
      method: 'POST',
      body: JSON.stringify(payload)
    });
    createdSales.push(sale);
  }

  state.cart = [];
  await loadData();
  state.view = 'sales';
  render();
  alert(`Sale completed for ${createdSales.length} line item(s).`);
}

function holdCart() {
  if (!state.cart.length) return;
  const label = prompt('Hold label', `Held ${new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`) || `Held ${new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`;
  state.holds.push({
    label,
    createdAt: Date.now(),
    items: structuredClone(state.cart)
  });
  saveHolds();
  state.cart = [];
  render();
}

function restoreHold(index) {
  const hold = state.holds[index];
  if (!hold) return;
  state.cart = structuredClone(hold.items || []);
  render();
}

function loadLastHold() {
  if (!state.holds.length) return;
  restoreHold(state.holds.length - 1);
}

async function sendChat() {
  const input = document.getElementById('chatInput');
  const message = (input?.value || '').trim();
  if (!message) return;
  state.chatbotMessages.push({ role: 'user', text: message });
  input.value = '';
  render();

  try {
    const response = await fetchJson('/api/chatbot/chat', {
      method: 'POST',
      body: JSON.stringify({
        message,
        business_id: state.session.businessId,
        employee_id: state.session.employeeId || null,
        subshop_mode: false
      })
    });
    const reply = response?.response || response?.reply || response?.message || JSON.stringify(response);
    state.chatbotMessages.push({ role: 'bot', text: reply });
  } catch (error) {
    state.chatbotMessages.push({ role: 'bot', text: `Chatbot error: ${error.message}` });
  }

  render();
}

function bindApp() {
  document.querySelectorAll('[data-view]').forEach(button => {
    button.addEventListener('click', () => {
      const view = button.getAttribute('data-view');
      if (view === 'logout') {
        clearSession();
        state.cart = [];
        state.view = 'dashboard';
        render();
        return;
      }
      setView(view);
    });
  });

  document.querySelectorAll('[data-action="toggle-sidebar"]').forEach(button => {
    button.addEventListener('click', () => {
      state.sidebarCollapsed = !state.sidebarCollapsed;
      saveSidebarCollapsed(state.sidebarCollapsed);
      render();
    });
  });

  document.querySelectorAll('[data-panel]').forEach(button => {
    button.addEventListener('click', () => {
      state.inventoryPanel = button.getAttribute('data-panel');
      if (state.inventoryPanel === 'pos') {
        state.view = 'inventory';
      }
      render();
    });
  });

  document.querySelectorAll('[data-action]').forEach(button => {
    button.addEventListener('click', async () => {
      const action = button.getAttribute('data-action');
      const productId = button.getAttribute('data-product-id');
      try {
        if (action === 'add-to-cart') addToCart(productId);
        if (action === 'increase-qty') updateQty(productId, 1);
        if (action === 'decrease-qty') updateQty(productId, -1);
        if (action === 'remove-cart-item') removeCartItem(productId);
        if (action === 'new-product') setProductDraft(null);
        if (action === 'clear-product-form') setProductDraft(null);
        if (action === 'edit-product') setProductDraft(state.products.find(item => String(item.id) === String(productId)) || null);
        if (action === 'delete-product') await deleteProduct(productId);
        if (action === 'save-product') await saveProduct();
        if (action === 'clear-cart') clearCart();
        if (action === 'checkout') await checkout();
        if (action === 'hold-cart') holdCart();
        if (action === 'restore-hold') restoreHold(Number(button.getAttribute('data-hold-index')));
        if (action === 'load-last-hold') loadLastHold();
        if (action === 'send-chat') await sendChat();
        if (action === 'refresh-products' || action === 'refresh-sales') await loadData();
      } catch (error) {
        alert(error.message);
      }
    });
  });

  const searchInput = document.getElementById('searchInput') || document.getElementById('inventorySearch');
  if (searchInput) {
    searchInput.addEventListener('input', event => {
      state.search = event.target.value;
      render();
    });
  }

  const categorySelect = document.getElementById('categorySelect');
  if (categorySelect) {
    categorySelect.addEventListener('change', event => {
      state.category = event.target.value;
      render();
    });
  }
}

function bindAuth() {
  const tabs = Array.from(document.querySelectorAll('[data-auth-tab]'));
  tabs.forEach(tab => {
    tab.addEventListener('click', () => {
      state.authMode = tab.getAttribute('data-auth-tab') || 'business';
      tabs.forEach(item => item.classList.remove('active'));
      tab.classList.add('active');
      document.querySelectorAll('[data-auth-panel]').forEach(panel => {
        panel.style.display = panel.getAttribute('data-auth-panel') === tab.getAttribute('data-auth-tab') ? 'block' : 'none';
      });
    });
  });

  const loginForm = document.getElementById('loginForm');
  if (loginForm) {
    loginForm.addEventListener('submit', async event => {
      event.preventDefault();
      const error = await safeAction(() => performLogin(loginForm));
      if (error) {
        state.notice = `Login failed: ${error.message}`;
        render();
      }
    });
  }

  const registerForm = document.getElementById('registerForm');
  if (registerForm) {
    registerForm.addEventListener('submit', async event => {
      event.preventDefault();
      const error = await safeAction(() => performRegister(registerForm));
      if (error) {
        state.notice = `Registration failed: ${error.message}`;
        render();
      }
    });
  }

  const subshopLoginForm = document.getElementById('subshopLoginForm');
  if (subshopLoginForm) {
    subshopLoginForm.addEventListener('submit', async event => {
      event.preventDefault();
      const error = await safeAction(() => performSubshopLogin(subshopLoginForm));
      if (error) {
        state.notice = `Subshop login failed: ${error.message}`;
        render();
      }
    });
  }

  const loginButton = document.getElementById('loginSubmit');
  if (loginButton) {
    loginButton.addEventListener('click', async () => {
      const loginForm = document.getElementById('loginForm');
      const error = await safeAction(() => performLogin(loginForm));
      if (error) {
        state.notice = `Login failed: ${error.message}`;
        render();
      }
    });
  }

  const subshopLoginButton = document.getElementById('subshopLoginSubmit');
  if (subshopLoginButton) {
    subshopLoginButton.addEventListener('click', async () => {
      const subshopLoginForm = document.getElementById('subshopLoginForm');
      const error = await safeAction(() => performSubshopLogin(subshopLoginForm));
      if (error) {
        state.notice = `Subshop login failed: ${error.message}`;
        render();
      }
    });
  }

  const registerButton = document.getElementById('registerSubmit');
  if (registerButton) {
    registerButton.addEventListener('click', async () => {
      const registerForm = document.getElementById('registerForm');
      const error = await safeAction(() => performRegister(registerForm));
      if (error) {
        state.notice = `Registration failed: ${error.message}`;
        render();
      }
    });
  }
}

async function safeAction(action) {
  try {
    await action();
    return null;
  } catch (error) {
    return error;
  }
}

function toSession(business) {
  return {
    businessId: business.id,
    businessName: business.businessName,
    ownerName: business.ownerName,
    businessCategory: business.businessCategory,
    location: business.location,
    phone: business.phone,
    email: business.email
  };
}

function renderAuth() {
  return `
    <div class="login-wrap">
      <div class="login-card">
        <section class="hero">
          <div class="brand">
            <div class="brand-mark">${icon('dashboard')}</div>
            <div>SBMS ERP</div>
          </div>
          <div style="margin-top:24px;">
            <h1 style="font-size:42px; line-height:1.05; margin:0;">ERP for the SBMS business stack.</h1>
            <p style="margin-top:14px; max-width:520px; color:rgba(255,255,255,.88);">
              A clean web system that mirrors the app's visual style and adds POS, inventory, sales, and chatbot access.
            </p>
          </div>
          <div class="stat">
            <div class="spot"><strong>✓</strong> Same backend API structure</div>
            <div class="spot"><strong>✓</strong> POS flow with hold-ready cart</div>
            <div class="spot"><strong>✓</strong> Existing data ready</div>
          </div>
        <div class="footer-note">Connected to SBMS</div>
      </section>
        <section class="form-panel">
          <div class="pill-row">
            <button class="pill active" data-auth-tab="login">Login</button>
            <button class="pill" data-auth-tab="register">Register</button>
          </div>
          <div data-auth-panel="login" style="margin-top:18px;">
            <h2>Welcome back</h2>
            <p class="muted">Use the existing SBMS business credentials.</p>
            <form id="loginForm" class="form-grid">
              <input class="input" name="email" type="email" placeholder="Email" required />
              <input class="input" name="password" type="password" placeholder="Password" required />
              <button id="loginSubmit" class="btn btn-primary" type="button">${icon('user')} Sign in</button>
            </form>
          </div>
          <div data-auth-panel="register" style="margin-top:18px; display:none;">
            <h2>Create business</h2>
            <p class="muted">Registers against the existing Spring Boot auth endpoint.</p>
            <form id="registerForm" class="form-grid">
              <input class="input" name="businessName" placeholder="Business name" required />
              <input class="input" name="ownerName" placeholder="Owner name" required />
              <input class="input" name="email" type="email" placeholder="Email" required />
              <input class="input" name="phone" placeholder="Phone" required />
              <input class="input" name="businessCategory" placeholder="Business category" required />
              <input class="input" name="location" placeholder="Location" required />
              <input class="input" name="password" type="password" placeholder="Password" required />
              <button id="registerSubmit" class="btn btn-primary" type="button">${icon('add')} Register</button>
            </form>
          </div>
        </section>
      </div>
    </div>
  `;
}

function renderError(error) {
  return `<div class="login-wrap"><div class="card"><h1>Unable to start</h1><p class="muted">${escapeHtml(error.message)}</p></div></div>`;
}

function valueById(id) {
  const element = document.getElementById(id);
  return element ? element.value.trim() : '';
}

function formatMoney(value) {
  return new Intl.NumberFormat('en-KE', {
    style: 'currency',
    currency: 'KES',
    maximumFractionDigits: 2
  }).format(Number(value || 0));
}

function formatCompact(value) {
  return new Intl.NumberFormat('en-KE', {
    notation: 'compact',
    maximumFractionDigits: 1
  }).format(Number(value || 0));
}

function formatDateOverride(value) {
  if (!value) return '—';
  const date = typeof value === 'number' ? new Date(value) : new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return date.toLocaleString('en-KE', { dateStyle: 'medium', timeStyle: 'short' });
}

function isToday(value) {
  if (!value) return false;
  const date = typeof value === 'number' ? new Date(value) : new Date(value);
  if (Number.isNaN(date.getTime())) return false;
  const today = new Date();
  return date.toDateString() === today.toDateString();
}

function escapeHtml(value) {
  return String(value ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}

function icon(name) {
  const map = {
    dashboard: '▣',
    pos: '⌖',
    inventory: '▤',
    sales: '⇄',
    chatbot: '✦',
    logout: '⟲',
    add: '+',
    search: '⌕',
    cart: '◫',
    money: '₵',
    stock: '▢',
    user: '◉',
    lock: '⌧'
  };
  return map[name] || '•';
}

function formatDate(value) {
  if (!value) return '—';
  const date = typeof value === 'number' ? new Date(value) : new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return date.toLocaleString('en-KE', { dateStyle: 'medium', timeStyle: 'short' });
}

function renderAuthOverride() {
  const activeTab = state.authMode || 'business';
  const businessCards = state.topBusinesses.length
    ? state.topBusinesses.map(business => `
        <div class="spot" style="border-radius:18px; padding:14px; background:#f8faff; border:1px solid var(--border);">
          <div style="display:flex; align-items:center; justify-content:space-between; gap:12px;">
            <strong>${escapeHtml(business.businessName || 'Business')}</strong>
            <span class="pill">#${escapeHtml(business.id)}</span>
          </div>
          <div class="muted" style="margin-top:6px;">${escapeHtml(business.ownerName || 'Owner')} · ${escapeHtml(business.businessCategory || 'Business')}</div>
          <div class="muted" style="margin-top:4px;">${formatMoney(business.totalSales || 0)}</div>
        </div>
      `).join('')
    : '<div class="muted">No public business summary is available yet.</div>';

  return `
    <div class="login-wrap">
      <div class="login-card">
        <section class="hero">
          <div class="brand">
            <div class="brand-mark">${icon('dashboard')}</div>
            <div>SBMS ERP</div>
          </div>
          <div style="margin-top:24px;">
            <h1 style="font-size:42px; line-height:1.05; margin:0;">ERP for the SBMS business stack.</h1>
            <p style="margin-top:14px; max-width:520px; color:rgba(255,255,255,.88);">
              A clean web system that mirrors the app's visual style and adds POS, inventory, sales, chatbot access, and subshop login.
            </p>
          </div>
          <div class="stat">
            <div class="spot"><strong>✓</strong> Same backend API structure</div>
            <div class="spot"><strong>✓</strong> POS flow with hold-ready cart</div>
            <div class="spot"><strong>✓</strong> Existing data ready</div>
          </div>
          <div class="footer-note">Connected to SBMS</div>
        </section>
        <section class="form-panel">
          <div class="pill-row">
            <button class="pill ${activeTab === 'business' ? 'active' : ''}" data-auth-tab="business" type="button">Business Login</button>
            <button class="pill ${activeTab === 'subshop' ? 'active' : ''}" data-auth-tab="subshop" type="button">Subshop Login</button>
            <button class="pill ${activeTab === 'register' ? 'active' : ''}" data-auth-tab="register" type="button">Register</button>
          </div>

          <div data-auth-panel="business" style="margin-top:18px; display:${activeTab === 'business' ? 'block' : 'none'};">
            <h2>Welcome back</h2>
            <p class="muted">Use the existing SBMS business credentials.</p>
            <form id="loginForm" class="form-grid">
              <input class="input" name="email" type="email" placeholder="Email" required />
              <input class="input" name="password" type="password" placeholder="Password" required />
              <button id="loginSubmit" class="btn btn-primary" type="button">${icon('user')} Sign in</button>
            </form>
          </div>

          <div data-auth-panel="subshop" style="margin-top:18px; display:${activeTab === 'subshop' ? 'block' : 'none'};">
            <h2>Subshop login</h2>
            <p class="muted">Use the parent business details plus the subshop account credentials.</p>
            <form id="subshopLoginForm" class="form-grid">
              <input class="input" name="businessId" inputmode="numeric" placeholder="Business ID" />
              <input class="input" name="businessName" placeholder="Business name" required />
              <input class="input" name="ownerEmail" type="email" placeholder="Owner email" required />
              <input class="input" name="email" type="email" placeholder="Subshop email" required />
              <input class="input" name="password" type="password" placeholder="Password" required />
              <button id="subshopLoginSubmit" class="btn btn-primary" type="button">${icon('lock')} Enter subshop</button>
            </form>
          </div>

          <div data-auth-panel="register" style="margin-top:18px; display:${activeTab === 'register' ? 'block' : 'none'};">
            <h2>Create business</h2>
            <p class="muted">Registers against the existing Spring Boot auth endpoint.</p>
            <form id="registerForm" class="form-grid">
              <input class="input" name="businessName" placeholder="Business name" required />
              <input class="input" name="ownerName" placeholder="Owner name" required />
              <input class="input" name="email" type="email" placeholder="Email" required />
              <input class="input" name="phone" placeholder="Phone" required />
              <input class="input" name="businessCategory" placeholder="Business category" required />
              <input class="input" name="location" placeholder="Location" required />
              <input class="input" name="password" type="password" placeholder="Password" required />
              <button id="registerSubmit" class="btn btn-primary" type="button">${icon('add')} Register</button>
            </form>
          </div>

          <div style="margin-top:24px;">
            <h3 style="margin:0 0 12px;">Known businesses</h3>
            <p class="muted" style="margin-top:0;">These records come from your existing database and help confirm the backend connection.</p>
            <div class="grid cards-2">
              ${businessCards}
            </div>
          </div>
        </section>
      </div>
    </div>
  `;
}

(() => {
  icon = iconOverride;
  formatDate = formatDateOverride;
  renderAuth = renderAuthOverride;
})();
