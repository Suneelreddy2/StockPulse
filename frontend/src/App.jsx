import React, { useCallback, useEffect, useRef, useState } from 'react';
import { Menu, RefreshCw, AlertCircle } from 'lucide-react';
import { api } from './services/api';
import { usePolling } from './hooks/usePolling';
import Sidebar from './components/Sidebar';
import ToastContainer from './components/ToastContainer';
import StreamReasoningModal from './components/StreamReasoningModal';
import DashboardPage from './pages/DashboardPage';
import ProductsPage from './pages/ProductsPage';
import RecommendationsPage from './pages/RecommendationsPage';
import StrategySettingsPage from './pages/StrategySettingsPage';

const PAGE_TITLES = {
  dashboard: 'Executive Operations Dashboard',
  products: 'Product Inventory & Order Simulator',
  recommendations: 'AI Pricing & Replenishment Console',
  settings: 'Commerce Engine Strategy Settings',
};

export default function App() {
  const [activeTab, setActiveTab] = useState('dashboard');
  const [mobileOpen, setMobileOpen] = useState(false);

  const [stats, setStats] = useState(null);
  const [alerts, setAlerts] = useState(null);
  const [products, setProducts] = useState([]);
  const [pendingSuggestions, setPendingSuggestions] = useState({
    pricingSuggestions: [],
    reorderSuggestions: [],
  });
  const [allSuggestions, setAllSuggestions] = useState({
    pricingSuggestions: [],
    reorderSuggestions: [],
  });
  const [strategyStatus, setStrategyStatus] = useState(null);

  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [lastUpdated, setLastUpdated] = useState(null);
  const [error, setError] = useState(null);
  const [actionLoading, setActionLoading] = useState(null);
  const [toasts, setToasts] = useState([]);
  const fetchingRef = useRef(false);
  const streamAbortRef = useRef(null);

  const [streamState, setStreamState] = useState({
    open: false,
    productName: '',
    status: '',
    tokens: '',
    streaming: false,
    result: null,
    error: null,
  });

  const addToast = useCallback((message, type = 'success') => {
    const id = Date.now() + Math.random();
    setToasts((prev) => [...prev, { id, message, type }]);
    setTimeout(() => {
      setToasts((prev) => prev.filter((t) => t.id !== id));
    }, 4500);
  }, []);

  const dismissToast = useCallback((id) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const fetchAll = useCallback(async (isInitial = false, showManualToast = false) => {
    if (fetchingRef.current && !showManualToast) return;
    fetchingRef.current = true;
    if (isInitial) setLoading(true);
    else setRefreshing(true);

    try {
      const [statsRes, alertsRes, productsRes, pendingRes, allRes, stratRes] = await Promise.all([
        api.getDashboardStats(),
        api.getInventoryAlerts(),
        api.getProducts(),
        api.getPendingSuggestions(),
        api.getAllSuggestions(),
        api.getActiveStrategy(),
      ]);
      setStats(statsRes);
      setAlerts(alertsRes);
      setProducts(productsRes);
      setPendingSuggestions(pendingRes);
      setAllSuggestions(allRes);
      setStrategyStatus(stratRes);
      setLastUpdated(new Date());
      setError(null);
      if (showManualToast) {
        addToast('Dashboard data refreshed');
      }
    } catch (err) {
      const msg =
        err?.response?.data?.message ||
        err?.message ||
        'Unable to connect to StockPulse backend on http://localhost:8080';
      setError(msg);
      if (showManualToast) {
        addToast(msg, 'error');
      }
    } finally {
      fetchingRef.current = false;
      setLoading(false);
      setRefreshing(false);
    }
  }, [addToast]);

  useEffect(() => {
    fetchAll(true);
  }, [fetchAll]);

  useEffect(() => {
    return () => {
      streamAbortRef.current?.abort();
    };
  }, []);

  // Poll backend every 4 seconds to surface async agentic recommendations immediately
  usePolling(() => fetchAll(false), 4000, true);

  const extractError = (err) =>
    err?.response?.data?.message || err?.message || 'Operation failed';

  const handleSimulateOrder = async (productId, quantity = 1) => {
    setActionLoading(`order-${productId}`);
    try {
      const updated = await api.simulateOrder(productId, quantity);
      addToast(
        `Order simulated for ${updated.name} (-${quantity}). Stock: ${updated.stockLevel}, Velocity: ${updated.demandVelocity}. Async advisor triggered if threshold crossed.`
      );
      await fetchAll(false);
      setTimeout(() => fetchAll(false), 1200);
    } catch (err) {
      addToast(extractError(err), 'error');
    } finally {
      setActionLoading(null);
    }
  };

  const handleCreateProduct = async (payload) => {
    setActionLoading('create-product');
    try {
      const created = await api.createProduct(payload);
      addToast(`Created ${created.name} (${created.id})`);
      await fetchAll(false);
      return true;
    } catch (err) {
      addToast(extractError(err), 'error');
      return false;
    } finally {
      setActionLoading(null);
    }
  };

  const handleUpdateStock = async (productId, payload) => {
    setActionLoading(`stock-${productId}`);
    try {
      const updated = await api.updateStock(productId, payload);
      addToast(`Updated stock for ${updated.name} to ${updated.stockLevel}`);
      await fetchAll(false);
      setTimeout(() => fetchAll(false), 1200);
      return true;
    } catch (err) {
      addToast(extractError(err), 'error');
      return false;
    } finally {
      setActionLoading(null);
    }
  };

  const handleSuggestPricing = async (productId) => {
    setActionLoading(`price-${productId}`);
    try {
      const res = await api.suggestPricing(productId);
      addToast(
        `Pricing suggestion queued for ${res.productName}: $${Number(res.recommendedPrice).toFixed(2)} (${res.direction})`
      );
      await fetchAll(false);
    } catch (err) {
      addToast(extractError(err), 'error');
    } finally {
      setActionLoading(null);
    }
  };

  const handleSuggestReorder = async (productId) => {
    setActionLoading(`reorder-${productId}`);
    try {
      const res = await api.suggestReorder(productId);
      addToast(
        `Reorder suggestion queued for ${res.productName}: +${res.recommendedQuantity} units`
      );
      await fetchAll(false);
    } catch (err) {
      addToast(extractError(err), 'error');
    } finally {
      setActionLoading(null);
    }
  };

  const handleStreamPricing = (product) => {
    streamAbortRef.current?.abort();
    const controller = new AbortController();
    streamAbortRef.current = controller;

    setStreamState({
      open: true,
      productName: `${product.name} (${product.id})`,
      status: 'Connecting to SSE reasoning stream...',
      tokens: '',
      streaming: true,
      result: null,
      error: null,
    });

    api.streamPricingSuggestion(product.id, {
      signal: controller.signal,
      onStatus: (status) =>
        setStreamState((prev) => ({ ...prev, status })),
      onToken: (token) =>
        setStreamState((prev) => ({
          ...prev,
          tokens: prev.tokens ? `${prev.tokens} ${token}` : token,
        })),
      onComplete: (result) => {
        setStreamState((prev) => ({
          ...prev,
          streaming: false,
          status: 'Completed and persisted to approval queue.',
          result,
        }));
        addToast(`Streamed pricing suggestion saved for ${product.name}`);
        fetchAll(false);
      },
      onError: (err) => {
        setStreamState((prev) => ({
          ...prev,
          streaming: false,
          error: err.message || 'Streaming failed',
        }));
      },
    });
  };

  const handleCloseStreamModal = () => {
    streamAbortRef.current?.abort();
    streamAbortRef.current = null;
    setStreamState((prev) => ({ ...prev, open: false, streaming: false }));
  };

  const handleDecidePricing = async (suggestionId, status, approvedPrice = null) => {
    setActionLoading(`pricing-${suggestionId}`);
    try {
      const res = await api.decidePricingSuggestion(suggestionId, status, approvedPrice);
      const finalPrice = Number(res.merchantApprovedPrice ?? res.recommendedPrice);
      const aiPrice = Number(res.recommendedPrice);
      const wasEdited = status === 'ACCEPTED' && Math.abs(finalPrice - aiPrice) >= 0.005;

      addToast(
        status === 'ACCEPTED'
          ? wasEdited
            ? `Approved merchant-edited price for ${res.productName}: $${finalPrice.toFixed(2)} is now live (AI suggested $${aiPrice.toFixed(2)}).`
            : `Approved AI price update for ${res.productName}: $${finalPrice.toFixed(2)} is now live!`
          : `Rejected pricing suggestion for ${res.productName}. Current price unchanged.`
      );
      await fetchAll(false);
      return { ok: true, data: res };
    } catch (err) {
      const message = extractError(err);
      addToast(message, 'error');
      return { ok: false, message };
    } finally {
      setActionLoading(null);
    }
  };

  const handleDecideReorder = async (suggestionId, status) => {
    setActionLoading(`reorder-${suggestionId}`);
    try {
      const res = await api.decideReorderSuggestion(suggestionId, status);
      addToast(
        status === 'ACCEPTED'
          ? `Approved inbound shipment for ${res.productName}: +${res.recommendedQuantity} units added to stock.`
          : `Rejected reorder suggestion for ${res.productName}.`
      );
      await fetchAll(false);
    } catch (err) {
      addToast(extractError(err), 'error');
    } finally {
      setActionLoading(null);
    }
  };

  const handleSwitchStrategy = async (mode) => {
    setActionLoading(`strategy-${mode}`);
    try {
      const res = await api.switchStrategy(mode);
      setStrategyStatus(res);
      addToast(`Commerce strategy switched to ${res.activeStrategy} at runtime`);
      await fetchAll(false);
    } catch (err) {
      addToast(extractError(err), 'error');
    } finally {
      setActionLoading(null);
    }
  };

  const pendingCount =
    (pendingSuggestions?.pricingSuggestions?.length || 0) +
    (pendingSuggestions?.reorderSuggestions?.length || 0);

  return (
    <div className="flex min-h-screen bg-slate-50 text-slate-900">
      <Sidebar
        activeTab={activeTab}
        onSelectTab={setActiveTab}
        pendingCount={pendingCount}
        activeStrategy={strategyStatus?.activeStrategy}
        mobileOpen={mobileOpen}
        onCloseMobile={() => setMobileOpen(false)}
      />

      <div className="flex flex-1 flex-col min-w-0">
        <header className="sticky top-0 z-20 flex h-16 items-center justify-between border-b border-slate-200 bg-white/95 px-4 backdrop-blur sm:px-6">
          <div className="flex items-center gap-3">
            <button
              onClick={() => setMobileOpen(true)}
              className="rounded-lg p-1.5 text-slate-600 hover:bg-slate-100 lg:hidden"
              aria-label="Open menu"
            >
              <Menu className="h-5 w-5" />
            </button>
            <div>
              <h1 className="text-lg font-bold text-slate-900">
                {PAGE_TITLES[activeTab]}
              </h1>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <span className="hidden text-xs text-slate-400 sm:inline">
              Auto-polling every 4s
              {lastUpdated ? ` · Updated ${lastUpdated.toLocaleTimeString()}` : ''}
            </span>
            <button
              type="button"
              disabled={refreshing}
              onClick={() => fetchAll(false, true)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${refreshing ? 'animate-spin' : ''}`} />
              {refreshing ? 'Refreshing...' : 'Refresh'}
            </button>
          </div>
        </header>

        <main className="flex-1 p-4 sm:p-6">
          {error && (
            <div className="mb-6 flex items-center gap-3 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">
              <AlertCircle className="h-5 w-5 shrink-0 text-rose-600" />
              <div>
                <strong>Connection Error:</strong> {error}
              </div>
            </div>
          )}

          {loading ? (
            <div className="flex h-64 items-center justify-center">
              <div className="flex items-center gap-3 text-sm font-medium text-slate-500">
                <RefreshCw className="h-5 w-5 animate-spin text-indigo-600" />
                Loading StockPulse telemetry...
              </div>
            </div>
          ) : (
            <>
              {activeTab === 'dashboard' && (
                <DashboardPage
                  stats={stats}
                  alerts={alerts}
                  products={products}
                  pendingSuggestions={pendingSuggestions}
                  onNavigate={setActiveTab}
                  onSimulateOrder={handleSimulateOrder}
                />
              )}
              {activeTab === 'products' && (
                <ProductsPage
                  products={products}
                  onSimulateOrder={handleSimulateOrder}
                  onCreateProduct={handleCreateProduct}
                  onUpdateStock={handleUpdateStock}
                  onSuggestPricing={handleSuggestPricing}
                  onSuggestReorder={handleSuggestReorder}
                  onStreamPricing={handleStreamPricing}
                  actionLoading={actionLoading}
                />
              )}
              {activeTab === 'recommendations' && (
                <RecommendationsPage
                  pendingSuggestions={pendingSuggestions}
                  allSuggestions={allSuggestions}
                  onDecidePricing={handleDecidePricing}
                  onDecideReorder={handleDecideReorder}
                  actionLoading={actionLoading}
                />
              )}
              {activeTab === 'settings' && (
                <StrategySettingsPage
                  strategyStatus={strategyStatus}
                  onSwitchStrategy={handleSwitchStrategy}
                  actionLoading={actionLoading}
                />
              )}
            </>
          )}
        </main>
      </div>

      <StreamReasoningModal
        streamState={streamState}
        onClose={handleCloseStreamModal}
      />

      <ToastContainer toasts={toasts} onDismiss={dismissToast} />
    </div>
  );
}
