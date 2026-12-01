import axios from 'axios';

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

const client = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15000,
});

export const api = {
  // Dashboard & Alerts
  getDashboardStats: () => client.get('/dashboard/stats').then((r) => r.data),
  getInventoryAlerts: () => client.get('/inventory/alerts').then((r) => r.data),

  // Products
  getProducts: (params = {}) => {
    const cleanParams = {};
    if (params.status) cleanParams.status = params.status;
    if (params.category) cleanParams.category = params.category;
    return client.get('/products', { params: cleanParams }).then((r) => r.data);
  },
  getProduct: (id) => client.get(`/products/${id}`).then((r) => r.data),
  getPriceHistory: (id) => client.get(`/products/${id}/price-history`).then((r) => r.data),
  createProduct: (payload) => client.post('/products', payload).then((r) => r.data),
  updateStock: (id, payload) => client.patch(`/products/${id}/stock`, payload).then((r) => r.data),
  simulateOrder: (id, quantity = 1) =>
    client.post(`/products/${id}/orders`, { quantity }).then((r) => r.data),

  // Suggestions
  getPendingSuggestions: () => client.get('/suggestions/pending').then((r) => r.data),
  getAllSuggestions: () => client.get('/suggestions').then((r) => r.data),
  suggestPricing: (id) => client.post(`/products/${id}/suggest-pricing`).then((r) => r.data),
  suggestReorder: (id) => client.post(`/products/${id}/suggest-reorder`).then((r) => r.data),
  decidePricingSuggestion: (id, status, approvedPrice = null) => {
    const payload = approvedPrice != null ? { status, approvedPrice } : { status };
    return client.patch(`/pricing-suggestions/${id}`, payload).then((r) => r.data);
  },
  decideReorderSuggestion: (id, status) =>
    client.patch(`/reorder-suggestions/${id}`, { status }).then((r) => r.data),

  // Strategy Settings
  getActiveStrategy: () => client.get('/strategies/active').then((r) => r.data),
  switchStrategy: (strategy) =>
    client.put('/strategies/active', { strategy }).then((r) => r.data),

  // SSE Streaming Pricing Suggestion
  streamPricingSuggestion: async (productId, { onStatus, onToken, onComplete, onError, signal }) => {
    let completed = false;
    let errored = false;

    const processEventBlock = (block) => {
      if (!block.trim()) return;
      const lines = block.split('\n');
      let eventName = 'message';
      const dataLines = [];
      for (const line of lines) {
        if (line.startsWith('event:')) {
          eventName = line.slice(6).trim();
        } else if (line.startsWith('data:')) {
          dataLines.push(line.slice(5).trim());
        }
      }
      const payload = dataLines.join('\n');
      if (eventName === 'status' && onStatus) onStatus(payload);
      if (eventName === 'token' && onToken) onToken(payload);
      if (eventName === 'error') {
        errored = true;
        if (onError) onError(new Error(payload || 'Streaming failed'));
      }
      if (eventName === 'complete') {
        completed = true;
        if (onComplete) {
          try {
            onComplete(JSON.parse(payload));
          } catch {
            onComplete(payload);
          }
        }
      }
    };

    try {
      const response = await fetch(`${API_BASE_URL}/products/${productId}/suggest-pricing/stream`, {
        method: 'POST',
        headers: { Accept: 'text/event-stream' },
        signal,
      });
      if (!response.ok || !response.body) {
        throw new Error(`HTTP ${response.status}`);
      }
      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';

      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n');
        const parts = buffer.split('\n\n');
        buffer = parts.pop() || '';
        for (const block of parts) {
          processEventBlock(block);
        }
      }

      buffer += decoder.decode().replace(/\r\n/g, '\n');
      if (buffer.trim()) {
        processEventBlock(buffer);
      }

      if (!completed && !errored && !signal?.aborted && onError) {
        onError(new Error('Streaming connection closed before completion'));
      }
    } catch (err) {
      if (err?.name === 'AbortError' || signal?.aborted) return;
      if (!errored && onError) onError(err);
    }
  },
};
