import React, { useEffect, useState } from 'react';
import { X } from 'lucide-react';

const INITIAL_PRODUCT_FORM = {
  sku: '',
  name: '',
  category: 'ELECTRONICS',
  currentPrice: '29.99',
  stockLevel: '25',
  reorderThreshold: '15',
  demandVelocity: '3',
  costPrice: '',
  supplierId: '',
};

export function CreateProductModal({ isOpen, onClose, onSubmit, submitting }) {
  const [form, setForm] = useState(INITIAL_PRODUCT_FORM);

  useEffect(() => {
    if (isOpen) {
      setForm(INITIAL_PRODUCT_FORM);
    }
  }, [isOpen]);

  if (!isOpen) return null;

  const handleSubmit = (e) => {
    e.preventDefault();
    onSubmit({
      sku: form.sku,
      name: form.name,
      category: form.category,
      currentPrice: parseFloat(form.currentPrice),
      stockLevel: parseInt(form.stockLevel, 10),
      reorderThreshold: parseInt(form.reorderThreshold, 10),
      demandVelocity: parseInt(form.demandVelocity || '0', 10),
      costPrice: form.costPrice ? parseFloat(form.costPrice) : null,
      supplierId: form.supplierId || null,
    });
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-lg rounded-xl bg-white shadow-xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <h3 className="text-lg font-semibold text-slate-900">Add New Product</h3>
          <button onClick={onClose} className="rounded p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600">
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4 p-6">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">SKU *</label>
              <input
                required
                value={form.sku}
                onChange={(e) => setForm({ ...form, sku: e.target.value })}
                placeholder="SKU-ELEC-009"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">Category *</label>
              <select
                value={form.category}
                onChange={(e) => setForm({ ...form, category: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              >
                <option value="ELECTRONICS">ELECTRONICS</option>
                <option value="APPAREL">APPAREL</option>
                <option value="HOME">HOME</option>
              </select>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">Product Name *</label>
            <input
              required
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
              placeholder="Smart Power Strip"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">Price ($) *</label>
              <input
                required
                type="number"
                step="0.01"
                min="0.01"
                value={form.currentPrice}
                onChange={(e) => setForm({ ...form, currentPrice: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">Stock *</label>
              <input
                required
                type="number"
                min="0"
                value={form.stockLevel}
                onChange={(e) => setForm({ ...form, stockLevel: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">Threshold *</label>
              <input
                required
                type="number"
                min="1"
                value={form.reorderThreshold}
                onChange={(e) => setForm({ ...form, reorderThreshold: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">Velocity</label>
              <input
                type="number"
                min="0"
                value={form.demandVelocity}
                onChange={(e) => setForm({ ...form, demandVelocity: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">Cost Price (Optional)</label>
              <input
                type="number"
                step="0.01"
                min="0"
                value={form.costPrice}
                onChange={(e) => setForm({ ...form, costPrice: e.target.value })}
                placeholder="12.00"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">Supplier ID (Optional)</label>
              <input
                value={form.supplierId}
                onChange={(e) => setForm({ ...form, supplierId: e.target.value })}
                placeholder="SUP-ELEC-01"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              {submitting ? 'Creating...' : 'Create Product'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

export function UpdateStockModal({ product, onClose, onSubmit, submitting }) {
  const [stockLevel, setStockLevel] = useState(product ? String(product.stockLevel) : '0');
  const [demandVelocity, setDemandVelocity] = useState(product ? String(product.demandVelocity) : '0');

  if (!product) return null;

  const handleSubmit = (e) => {
    e.preventDefault();
    onSubmit(product.id, {
      stockLevel: parseInt(stockLevel, 10),
      demandVelocity: parseInt(demandVelocity, 10),
    });
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-md rounded-xl bg-white shadow-xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div>
            <h3 className="text-lg font-semibold text-slate-900">Adjust Stock & Velocity</h3>
            <p className="text-xs text-slate-500">{product.name} ({product.id})</p>
          </div>
          <button onClick={onClose} className="rounded p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600">
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4 p-6">
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">
              Stock Level (Threshold: {product.reorderThreshold})
            </label>
            <input
              required
              type="number"
              min="0"
              value={stockLevel}
              onChange={(e) => setStockLevel(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600">
              24h Demand Velocity
            </label>
            <input
              required
              type="number"
              min="0"
              value={demandVelocity}
              onChange={(e) => setDemandVelocity(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              {submitting ? 'Saving...' : 'Save Stock Update'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
