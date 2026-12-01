import React, { useEffect, useState } from 'react';
import {
  Package,
  AlertTriangle,
  DollarSign,
  PackageCheck,
  Zap,
  ArrowRight,
  Clock,
  TrendingUp,
  Grid3X3,
} from 'lucide-react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  AreaChart,
  Area,
  ReferenceLine,
  XAxis,
  YAxis,
  Tooltip,
  CartesianGrid,
  Legend,
} from 'recharts';
import { api } from '../services/api';
import { ProductStatusBadge, TriggerReasonBadge } from '../components/StatusBadge';

function getHeatmapTone(product) {
  if (product.stockLevel === 0) {
    return {
      card: 'border-rose-300 bg-rose-50 hover:border-rose-400',
      badge: 'bg-rose-600 text-white',
      label: 'OUT OF STOCK',
    };
  }
  const ratio = product.reorderThreshold > 0 ? product.stockLevel / product.reorderThreshold : 1;
  if (ratio < 1) {
    return {
      card: 'border-amber-300 bg-amber-50 hover:border-amber-400',
      badge: 'bg-amber-600 text-white',
      label: 'BELOW THRESHOLD',
    };
  }
  if (ratio <= 1.5) {
    return {
      card: 'border-sky-300 bg-sky-50 hover:border-sky-400',
      badge: 'bg-sky-600 text-white',
      label: 'WATCH',
    };
  }
  return {
    card: 'border-emerald-300 bg-emerald-50 hover:border-emerald-400',
    badge: 'bg-emerald-600 text-white',
    label: 'HEALTHY',
  };
}

export default function DashboardPage({
  stats,
  alerts,
  products,
  pendingSuggestions,
  onNavigate,
  onSimulateOrder,
}) {
  const [selectedProductId, setSelectedProductId] = useState('PRD-001');
  const [priceHistory, setPriceHistory] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(false);

  useEffect(() => {
    if (!products?.length) return;
    if (!products.some((p) => p.id === selectedProductId)) {
      setSelectedProductId(products[0].id);
    }
  }, [products, selectedProductId]);

  useEffect(() => {
    if (!selectedProductId) return;
    let active = true;
    setHistoryLoading(true);
    api
      .getPriceHistory(selectedProductId)
      .then((data) => {
        if (active) setPriceHistory(data || []);
      })
      .catch(() => {
        if (active) setPriceHistory([]);
      })
      .finally(() => {
        if (active) setHistoryLoading(false);
      });
    return () => {
      active = false;
    };
  }, [selectedProductId]);

  // Smooth background refresh of selected product's price history without flicker
  useEffect(() => {
    if (!selectedProductId) return;
    let active = true;
    api
      .getPriceHistory(selectedProductId)
      .then((data) => {
        if (active && data) setPriceHistory(data);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [selectedProductId, products]);

  const kpis = [
    {
      label: 'Total Products',
      value: stats?.totalProducts ?? 0,
      sub: `${stats?.outOfStockProducts ?? 0} out of stock`,
      icon: Package,
      accent: 'bg-indigo-50 text-indigo-600',
      targetTab: 'products',
    },
    {
      label: 'Low-Stock Alerts',
      value: stats?.lowStockProducts ?? 0,
      sub: 'Below reorder threshold',
      icon: AlertTriangle,
      accent: 'bg-rose-50 text-rose-600',
      targetTab: 'products',
    },
    {
      label: 'Pending Pricing Reviews',
      value: stats?.pendingPricingSuggestions ?? 0,
      sub: 'Awaiting human approval',
      icon: DollarSign,
      accent: 'bg-amber-50 text-amber-600',
      targetTab: 'recommendations',
    },
    {
      label: 'Pending Reorder Reviews',
      value: stats?.pendingReorderSuggestions ?? 0,
      sub: `${stats?.demandSpikeProducts ?? 0} demand spikes active`,
      icon: PackageCheck,
      accent: 'bg-violet-50 text-violet-600',
      targetTab: 'recommendations',
    },
  ];

  const chartData = (products || []).map((p) => ({
    name: p.id,
    stock: p.stockLevel,
    threshold: p.reorderThreshold,
    velocity: p.demandVelocity,
  }));

  const selectedProduct = (products || []).find((p) => p.id === selectedProductId);
  const pendingPriceForSelected = (pendingSuggestions?.pricingSuggestions || []).find(
    (s) => s.productId === selectedProductId
  );

  const baseHistoryData = priceHistory.map((entry, idx) => ({
    label:
      idx === 0
        ? `Initial (${new Date(entry.recordedAt).toLocaleDateString()})`
        : `${new Date(entry.recordedAt).toLocaleTimeString()} (${entry.triggerReason})`,
    shortLabel: `#${idx + 1} ${entry.triggerReason === 'INITIAL' ? 'Init' : entry.triggerReason.slice(0, 6)}`,
    price: Number(entry.price),
    triggerReason: entry.triggerReason,
    note: entry.note,
  }));

  const historyChartData =
    baseHistoryData.length === 1 && selectedProduct
      ? [
          ...baseHistoryData,
          {
            label: 'Current Live Price',
            shortLabel: 'Live',
            price: Number(selectedProduct.currentPrice),
            triggerReason: 'CURRENT',
            note: 'Current active price',
          },
        ]
      : baseHistoryData;

  const yValues = historyChartData.map((d) => d.price);
  if (pendingPriceForSelected) {
    yValues.push(Number(pendingPriceForSelected.recommendedPrice));
  }
  const minY = yValues.length ? Math.floor((Math.min(...yValues) * 0.94) * 100) / 100 : 0;
  const maxY = yValues.length ? Math.ceil((Math.max(...yValues) * 1.06) * 100) / 100 : 100;

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {kpis.map((kpi) => {
          const Icon = kpi.icon;
          return (
            <button
              type="button"
              key={kpi.label}
              onClick={() => onNavigate(kpi.targetTab)}
              className="w-full rounded-xl border border-slate-200 bg-white p-5 text-left shadow-sm transition-all hover:border-indigo-300 hover:shadow"
            >
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  {kpi.label}
                </span>
                <div className={`rounded-lg p-2 ${kpi.accent}`}>
                  <Icon className="h-4 w-4" />
                </div>
              </div>
              <div className="mt-3 text-3xl font-bold text-slate-900">{kpi.value}</div>
              <p className="mt-1 text-xs text-slate-500">{kpi.sub}</p>
            </button>
          );
        })}
      </div>

      {/* Stock Heatmap */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Grid3X3 className="h-5 w-5 text-indigo-600" />
            <div>
              <h2 className="text-base font-semibold text-slate-900">
                Inventory Coverage Stock Heatmap
              </h2>
              <p className="text-xs text-slate-500">
                Coverage ratio (stock ÷ threshold). Click any SKU tile to inspect its price history below.
              </p>
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2 text-[11px] font-semibold">
            <span className="rounded bg-rose-100 px-2 py-0.5 text-rose-800">0% Out</span>
            <span className="rounded bg-amber-100 px-2 py-0.5 text-amber-800">&lt;100% Low</span>
            <span className="rounded bg-sky-100 px-2 py-0.5 text-sky-800">100–150% Watch</span>
            <span className="rounded bg-emerald-100 px-2 py-0.5 text-emerald-800">&gt;150% Healthy</span>
          </div>
        </div>

        <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-4 xl:grid-cols-8">
          {(products || []).map((p) => {
            const tone = getHeatmapTone(p);
            const coveragePct =
              p.reorderThreshold > 0
                ? Math.round((p.stockLevel / p.reorderThreshold) * 100)
                : 100;
            const isSelected = p.id === selectedProductId;

            return (
              <button
                type="button"
                key={p.id}
                onClick={() => setSelectedProductId(p.id)}
                className={`rounded-lg border p-3 text-left transition-all ${tone.card} ${
                  isSelected ? 'ring-2 ring-indigo-600 ring-offset-1' : ''
                }`}
              >
                <div className="flex items-center justify-between gap-1">
                  <span className="font-mono text-[11px] font-bold text-slate-700">{p.id}</span>
                  <span className={`rounded px-1.5 py-0.5 text-[10px] font-bold ${tone.badge}`}>
                    {coveragePct}%
                  </span>
                </div>
                <p className="mt-1.5 truncate text-xs font-semibold text-slate-900" title={p.name}>
                  {p.name}
                </p>
                <div className="mt-2 flex items-center justify-between text-[11px] text-slate-600">
                  <span>
                    {p.stockLevel}/{p.reorderThreshold}
                  </span>
                  <span>${Number(p.currentPrice).toFixed(2)}</span>
                </div>
              </button>
            );
          })}
        </div>
      </div>

      {/* Per-Product Price History Chart & Stock vs Threshold */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <TrendingUp className="h-5 w-5 text-emerald-600" />
              <div>
                <h2 className="text-base font-semibold text-slate-900">
                  Per-Product Price History
                </h2>
                <p className="text-xs text-slate-500">
                  Approved price evolution across trigger events
                </p>
              </div>
            </div>
            <select
              value={selectedProductId}
              onChange={(e) => setSelectedProductId(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 focus:border-indigo-500 focus:outline-none"
            >
              {(products || []).map((p) => (
                <option key={p.id} value={p.id}>
                  {p.id} — {p.name}
                </option>
              ))}
            </select>
          </div>

          {selectedProduct && (
            <div className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-lg bg-slate-50 px-3.5 py-2 text-xs">
              <span>
                Live Price: <strong className="text-slate-900">${Number(selectedProduct.currentPrice).toFixed(2)}</strong>
                {selectedProduct.costPrice != null && (
                  <span className="ml-2 text-slate-500">
                    (Cost: ${Number(selectedProduct.costPrice).toFixed(2)})
                  </span>
                )}
              </span>
              {pendingPriceForSelected && (
                <button
                  type="button"
                  onClick={() => onNavigate('recommendations')}
                  className="rounded-full bg-amber-100 px-2.5 py-0.5 font-semibold text-amber-800 hover:bg-amber-200"
                >
                  Pending Proposal: ${Number(pendingPriceForSelected.recommendedPrice).toFixed(2)} ({pendingPriceForSelected.direction})
                </button>
              )}
            </div>
          )}

          <div className="mt-4 h-56 w-full">
            {historyLoading ? (
              <div className="flex h-full items-center justify-center text-xs text-slate-400">
                Loading price history...
              </div>
            ) : historyChartData.length > 0 ? (
              <ResponsiveContainer width="100%" height="100%">
                <AreaChart data={historyChartData} margin={{ top: 8, right: 16, left: -5, bottom: 5 }}>
                  <defs>
                    <linearGradient id="priceFill" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="#10b981" stopOpacity={0.28} />
                      <stop offset="95%" stopColor="#10b981" stopOpacity={0.02} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="shortLabel" tick={{ fontSize: 11, fill: '#64748b' }} />
                  <YAxis
                    domain={[minY, maxY]}
                    tickFormatter={(v) => `$${Number(v).toFixed(0)}`}
                    tick={{ fontSize: 11, fill: '#64748b' }}
                  />
                  <Tooltip
                    formatter={(value) => [`$${Number(value).toFixed(2)}`, 'Price']}
                    labelFormatter={(_, payload) => payload?.[0]?.payload?.label || ''}
                  />
                  <Area
                    type="monotone"
                    dataKey="price"
                    stroke="#059669"
                    strokeWidth={2.5}
                    fill="url(#priceFill)"
                    dot={{ r: 4, fill: '#059669' }}
                    activeDot={{ r: 6 }}
                  />
                  {pendingPriceForSelected && (
                    <ReferenceLine
                      y={Number(pendingPriceForSelected.recommendedPrice)}
                      stroke="#d97706"
                      strokeDasharray="5 5"
                      label={{
                        value: `Pending: $${Number(pendingPriceForSelected.recommendedPrice).toFixed(2)}`,
                        position: 'insideTopRight',
                        fill: '#b45309',
                        fontSize: 11,
                        fontWeight: 600,
                      }}
                    />
                  )}
                </AreaChart>
              </ResponsiveContainer>
            ) : (
              <div className="flex h-full items-center justify-center text-xs text-slate-400">
                No price history recorded for this product yet.
              </div>
            )}
          </div>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-base font-semibold text-slate-900">
            Stock Level vs Reorder Threshold
          </h2>
          <p className="mt-0.5 text-xs text-slate-500">
            Real-time inventory headroom across active catalog SKUs
          </p>
          <div className="mt-4 h-64 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={chartData} margin={{ top: 5, right: 16, left: -10, bottom: 5 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                <XAxis dataKey="name" tick={{ fontSize: 11, fill: '#64748b' }} />
                <YAxis tick={{ fontSize: 11, fill: '#64748b' }} />
                <Tooltip />
                <Legend wrapperStyle={{ fontSize: 12 }} />
                <Bar dataKey="stock" name="Current Stock" fill="#4f46e5" radius={[4, 4, 0, 0]} />
                <Bar dataKey="threshold" name="Reorder Threshold" fill="#f59e0b" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        {/* Inventory Alerts */}
        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <AlertTriangle className="h-5 w-5 text-rose-600" />
              <h2 className="text-base font-semibold text-slate-900">Inventory Alerts</h2>
            </div>
            <button
              onClick={() => onNavigate('recommendations')}
              className="inline-flex items-center gap-1 text-xs font-semibold text-indigo-600 hover:text-indigo-700"
            >
              Review <ArrowRight className="h-3.5 w-3.5" />
            </button>
          </div>
          <p className="mt-1 text-xs text-slate-500">
            SKUs below their reorder threshold automatically queue AI proposals.
          </p>

          <div className="mt-4 space-y-2.5">
            {alerts?.lowStockProducts?.length ? (
              alerts.lowStockProducts.map((p) => (
                <div
                  key={p.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-rose-100 bg-rose-50/50 px-3 py-2.5"
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-xs font-semibold text-slate-900">{p.name}</span>
                      <ProductStatusBadge status={p.status} />
                    </div>
                    <p className="mt-0.5 text-[11px] text-slate-600">
                      {p.id} · Stock: <strong className="text-rose-700">{p.stockLevel}</strong> /{' '}
                      {p.reorderThreshold} · ${Number(p.currentPrice).toFixed(2)}
                    </p>
                  </div>
                  {p.stockLevel > 0 && (
                    <button
                      onClick={() => onSimulateOrder(p.id, 1)}
                      className="rounded-md bg-white px-2.5 py-1 text-xs font-semibold text-slate-700 ring-1 ring-slate-300 hover:bg-slate-50"
                    >
                      Sale (-1)
                    </button>
                  )}
                </div>
              ))
            ) : (
              <p className="py-6 text-center text-sm text-slate-400">
                All SKUs are above reorder thresholds.
              </p>
            )}
          </div>
        </div>

        {/* Demand Spike Alerts */}
        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Zap className="h-5 w-5 text-violet-600" />
              <h2 className="text-base font-semibold text-slate-900">Demand Spike Alerts</h2>
            </div>
            <button
              onClick={() => onNavigate('products')}
              className="inline-flex items-center gap-1 text-xs font-semibold text-indigo-600 hover:text-indigo-700"
            >
              Catalog <ArrowRight className="h-3.5 w-3.5" />
            </button>
          </div>
          <p className="mt-1 text-xs text-slate-500">
            Products whose 24h velocity exceeds 3x category peer average.
          </p>

          <div className="mt-4 space-y-2.5">
            {alerts?.demandSpikeProducts?.length ? (
              alerts.demandSpikeProducts.map((p) => (
                <div
                  key={p.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-violet-100 bg-violet-50/50 px-3 py-2.5"
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-xs font-semibold text-slate-900">{p.name}</span>
                      <span className="rounded-full bg-violet-100 px-2 py-0.5 text-[11px] font-semibold text-violet-700">
                        {p.demandVelocity}/24h
                      </span>
                    </div>
                    <p className="mt-0.5 text-[11px] text-slate-600">
                      {p.id} · {p.category} · Stock: {p.stockLevel} · $
                      {Number(p.currentPrice).toFixed(2)}
                    </p>
                  </div>
                  <ProductStatusBadge status={p.status} />
                </div>
              ))
            ) : (
              <div className="rounded-lg border border-dashed border-slate-200 p-5 text-center text-xs text-slate-500">
                No active demand spikes right now. Try simulating a viral order on{' '}
                <strong>PRD-008 (Hoodie — Heather Grey)</strong> in Product Inventory.
              </div>
            )}
          </div>
        </div>

        {/* Recent Inventory Signals */}
        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="flex items-center gap-2">
            <Clock className="h-4 w-4 text-slate-500" />
            <h2 className="text-base font-semibold text-slate-900">Recent Inventory Signals</h2>
          </div>
          <div className="mt-4 max-h-64 space-y-2.5 overflow-y-auto pr-1">
            {alerts?.recentSnapshots?.length ? (
              alerts.recentSnapshots.slice(0, 10).map((snap) => (
                <div
                  key={snap.id}
                  className="rounded-lg border border-slate-100 bg-slate-50 px-3 py-2 text-xs"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold text-slate-800">{snap.productName}</span>
                    <TriggerReasonBadge reason={snap.triggerReason} />
                  </div>
                  <div className="mt-1 flex items-center justify-between text-slate-500">
                    <span>
                      Stock: {snap.stockLevel} · Vel: {snap.demandVelocity}
                    </span>
                    <span>{new Date(snap.timestamp).toLocaleTimeString()}</span>
                  </div>
                </div>
              ))
            ) : (
              <p className="text-xs text-slate-400">No inventory snapshots recorded yet.</p>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
