import React, { useState } from 'react';
import {
  ShoppingBag,
  Sparkles,
  PackagePlus,
  Edit3,
  Plus,
  Radio,
} from 'lucide-react';
import { ProductStatusBadge } from '../components/StatusBadge';
import { CreateProductModal, UpdateStockModal } from '../components/ProductModal';

export default function ProductsPage({
  products,
  onSimulateOrder,
  onCreateProduct,
  onUpdateStock,
  onSuggestPricing,
  onSuggestReorder,
  onStreamPricing,
  actionLoading,
}) {
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [orderQuantities, setOrderQuantities] = useState({});
  const [createOpen, setCreateOpen] = useState(false);
  const [editingProduct, setEditingProduct] = useState(null);

  const filtered = (products || []).filter((p) => {
    const matchCategory = categoryFilter === 'ALL' || p.category === categoryFilter;
    const matchStatus = statusFilter === 'ALL' || p.status === statusFilter;
    return matchCategory && matchStatus;
  });

  const getQty = (id) => orderQuantities[id] || 1;

  const handleCreate = async (payload) => {
    const ok = await onCreateProduct(payload);
    if (ok) setCreateOpen(false);
  };

  const handleStockUpdate = async (id, payload) => {
    const ok = await onUpdateStock(id, payload);
    if (ok) setEditingProduct(null);
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="flex flex-wrap items-center gap-3">
          <div>
            <label className="mr-2 text-xs font-semibold uppercase text-slate-500">Category</label>
            <select
              value={categoryFilter}
              onChange={(e) => setCategoryFilter(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-700 focus:border-indigo-500 focus:outline-none"
            >
              <option value="ALL">All Categories</option>
              <option value="ELECTRONICS">ELECTRONICS</option>
              <option value="APPAREL">APPAREL</option>
              <option value="HOME">HOME</option>
            </select>
          </div>
          <div>
            <label className="mr-2 text-xs font-semibold uppercase text-slate-500">Status</label>
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-700 focus:border-indigo-500 focus:outline-none"
            >
              <option value="ALL">All Statuses</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="PRICE_REVIEW_PENDING">PRICE_REVIEW_PENDING</option>
              <option value="OUT_OF_STOCK">OUT_OF_STOCK</option>
            </select>
          </div>
        </div>

        <button
          onClick={() => setCreateOpen(true)}
          className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
        >
          <Plus className="h-4 w-4" />
          Add Product
        </button>
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-4 py-3.5">Product</th>
                <th className="px-4 py-3.5">SKU</th>
                <th className="px-4 py-3.5">Category</th>
                <th className="px-4 py-3.5">Price</th>
                <th className="px-4 py-3.5">Stock / Threshold</th>
                <th className="px-4 py-3.5">24h Velocity</th>
                <th className="px-4 py-3.5">Status</th>
                <th className="px-4 py-3.5 text-right">Actions &amp; Demo Controls</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {filtered.map((product) => {
                const isLow = product.stockLevel < product.reorderThreshold;
                const marginPct =
                  product.costPrice != null && product.currentPrice > 0
                    ? Math.round(
                        ((product.currentPrice - product.costPrice) / product.currentPrice) * 100
                      )
                    : null;

                return (
                  <tr key={product.id} className="hover:bg-slate-50/70">
                    <td className="px-4 py-3.5">
                      <div className="font-semibold text-slate-900">{product.name}</div>
                      <div className="text-xs text-slate-400">{product.id}</div>
                    </td>
                    <td className="px-4 py-3.5 font-mono text-xs text-slate-600">{product.sku}</td>
                    <td className="px-4 py-3.5">
                      <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700">
                        {product.category}
                      </span>
                    </td>
                    <td className="px-4 py-3.5">
                      <div className="font-semibold text-slate-900">
                        ${Number(product.currentPrice).toFixed(2)}
                      </div>
                      {marginPct !== null && (
                        <div className="text-[11px] text-slate-400">{marginPct}% margin</div>
                      )}
                    </td>
                    <td className="px-4 py-3.5">
                      <div className="flex items-center gap-1.5">
                        <span
                          className={`font-semibold ${
                            product.stockLevel === 0
                              ? 'text-rose-600'
                              : isLow
                              ? 'text-amber-600'
                              : 'text-slate-900'
                          }`}
                        >
                          {product.stockLevel}
                        </span>
                        <span className="text-slate-400">/ {product.reorderThreshold}</span>
                      </div>
                    </td>
                    <td className="px-4 py-3.5 font-medium text-slate-700">
                      {product.demandVelocity} / day
                    </td>
                    <td className="px-4 py-3.5">
                      <ProductStatusBadge status={product.status} />
                    </td>
                    <td className="px-4 py-3.5">
                      <div className="flex flex-wrap items-center justify-end gap-1.5">
                        <div className="flex items-center rounded-md border border-slate-300 bg-white">
                          <input
                            type="number"
                            min="1"
                            max={Math.max(1, product.stockLevel)}
                            value={getQty(product.id)}
                            onChange={(e) => {
                              const parsed = parseInt(e.target.value, 10);
                              setOrderQuantities({
                                ...orderQuantities,
                                [product.id]: Number.isNaN(parsed) ? 1 : Math.max(1, parsed),
                              });
                            }}
                            className="w-12 rounded-l-md border-r border-slate-200 px-1.5 py-1 text-center text-xs focus:outline-none"
                            title="Order quantity"
                          />
                          <button
                            disabled={product.stockLevel === 0 || actionLoading === `order-${product.id}`}
                            onClick={() => onSimulateOrder(product.id, getQty(product.id))}
                            className="inline-flex items-center gap-1 rounded-r-md bg-slate-900 px-2.5 py-1 text-xs font-semibold text-white hover:bg-slate-800 disabled:cursor-not-allowed disabled:bg-slate-300"
                          >
                            <ShoppingBag className="h-3 w-3" />
                            Simulate Sale
                          </button>
                        </div>

                        <button
                          onClick={() => setEditingProduct(product)}
                          title="Adjust Stock / Velocity"
                          className="inline-flex items-center gap-1 rounded-md border border-slate-300 bg-white px-2 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                        >
                          <Edit3 className="h-3 w-3" />
                          Stock
                        </button>

                        <button
                          disabled={actionLoading === `price-${product.id}`}
                          onClick={() => onSuggestPricing(product.id)}
                          title="Generate Pricing Suggestion"
                          className="inline-flex items-center gap-1 rounded-md border border-indigo-200 bg-indigo-50 px-2 py-1 text-xs font-semibold text-indigo-700 hover:bg-indigo-100 disabled:opacity-50"
                        >
                          <Sparkles className="h-3 w-3" />
                          Price
                        </button>

                        <button
                          onClick={() => onStreamPricing(product)}
                          title="Stream AI Pricing Reasoning (SSE)"
                          className="inline-flex items-center gap-1 rounded-md border border-violet-200 bg-violet-50 px-2 py-1 text-xs font-semibold text-violet-700 hover:bg-violet-100"
                        >
                          <Radio className="h-3 w-3" />
                          Stream
                        </button>

                        <button
                          disabled={actionLoading === `reorder-${product.id}`}
                          onClick={() => onSuggestReorder(product.id)}
                          title="Generate Reorder Suggestion"
                          className="inline-flex items-center gap-1 rounded-md border border-emerald-200 bg-emerald-50 px-2 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-100 disabled:opacity-50"
                        >
                          <PackagePlus className="h-3 w-3" />
                          Reorder
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
              {filtered.length === 0 && (
                <tr>
                  <td colSpan={8} className="px-4 py-10 text-center text-sm text-slate-400">
                    No products match the selected filters.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>

      <CreateProductModal
        isOpen={createOpen}
        onClose={() => setCreateOpen(false)}
        onSubmit={handleCreate}
        submitting={actionLoading === 'create-product'}
      />

      <UpdateStockModal
        key={editingProduct?.id || 'closed'}
        product={editingProduct}
        onClose={() => setEditingProduct(null)}
        onSubmit={handleStockUpdate}
        submitting={actionLoading === `stock-${editingProduct?.id}`}
      />
    </div>
  );
}
