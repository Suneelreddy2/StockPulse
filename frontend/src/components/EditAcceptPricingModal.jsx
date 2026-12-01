import React, { useEffect, useState } from 'react';
import { X, Bot, Check, AlertCircle, Pencil } from 'lucide-react';
import { DirectionBadge } from './StatusBadge';

export default function EditAcceptPricingModal({
  suggestion,
  onClose,
  onConfirm,
  submitting,
}) {
  const [priceInput, setPriceInput] = useState('');
  const [confirming, setConfirming] = useState(false);
  const [apiError, setApiError] = useState(null);

  useEffect(() => {
    if (suggestion) {
      setPriceInput(Number(suggestion.recommendedPrice).toFixed(2));
      setConfirming(false);
      setApiError(null);
    }
  }, [suggestion]);

  if (!suggestion) return null;

  const currentPrice = Number(suggestion.currentPrice);
  const aiPrice = Number(suggestion.recommendedPrice);
  const parsedPrice = Number(priceInput);
  const isNumberValid = priceInput.trim() !== '' && !Number.isNaN(parsedPrice) && Number.isFinite(parsedPrice);

  const minAllowed = Math.max(0.01, Math.round(currentPrice * 0.2 * 100) / 100);
  const maxAllowed = Math.round(currentPrice * 5.0 * 100) / 100;

  let validationError = null;
  if (!isNumberValid) {
    validationError = 'Enter a valid numeric price.';
  } else if (parsedPrice <= 0) {
    validationError = 'Final price must be greater than $0.00.';
  } else if (parsedPrice < minAllowed || parsedPrice > maxAllowed) {
    validationError = `Final price must be between $${minAllowed.toFixed(2)} and $${maxAllowed.toFixed(2)} (0.2x–5.0x of current price).`;
  }

  const normalizedPrice = isNumberValid ? Math.round(parsedPrice * 100) / 100 : null;
  const diffFromCurrent = normalizedPrice != null ? normalizedPrice - currentPrice : 0;
  const pctFromCurrent =
    normalizedPrice != null && currentPrice > 0
      ? ((diffFromCurrent / currentPrice) * 100).toFixed(1)
      : '0.0';

  const diffFromAi = normalizedPrice != null ? normalizedPrice - aiPrice : 0;
  const pctFromAi =
    normalizedPrice != null && aiPrice > 0
      ? ((diffFromAi / aiPrice) * 100).toFixed(1)
      : '0.0';

  const isEdited = normalizedPrice != null && Math.abs(diffFromAi) >= 0.005;

  const handleProceed = (e) => {
    e.preventDefault();
    if (validationError || submitting) return;
    setApiError(null);
    setConfirming(true);
  };

  const handleSubmitFinal = async () => {
    if (validationError || submitting || normalizedPrice == null) return;
    setApiError(null);
    const result = await onConfirm(suggestion.id, 'ACCEPTED', normalizedPrice);
    if (result?.ok) {
      onClose();
    } else {
      setConfirming(false);
      setApiError(result?.message || 'Failed to approve pricing update.');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-xl rounded-xl bg-white shadow-xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div className="flex items-center gap-2.5">
            <div className="rounded-lg bg-indigo-50 p-2 text-indigo-600">
              <Pencil className="h-4 w-4" />
            </div>
            <div>
              <h3 className="text-base font-bold text-slate-900">
                Edit &amp; Accept Pricing Recommendation
              </h3>
              <p className="text-xs text-slate-500">
                {suggestion.productName} ({suggestion.productId} · {suggestion.productSku})
              </p>
            </div>
          </div>
          <button
            type="button"
            disabled={submitting}
            onClick={onClose}
            className="rounded p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600 disabled:opacity-50"
            aria-label="Close modal"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleProceed} className="space-y-4 p-6">
          {/* Read-only Baseline Comparison */}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-3.5">
              <span className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">
                Current Product Price (Read-Only)
              </span>
              <p className="mt-1 text-xl font-bold text-slate-800">
                ${currentPrice.toFixed(2)}
              </p>
            </div>

            <div className="rounded-lg border border-indigo-200 bg-indigo-50/70 p-3.5">
              <div className="flex items-center justify-between">
                <span className="text-[11px] font-semibold uppercase tracking-wider text-indigo-600">
                  AI Recommendation (Preserved)
                </span>
                <DirectionBadge direction={suggestion.direction} />
              </div>
              <div className="mt-1 flex items-baseline justify-between">
                <span className="text-xl font-bold text-indigo-900">
                  ${aiPrice.toFixed(2)}
                </span>
                <span className="text-xs font-semibold text-indigo-700">
                  {Math.round(suggestion.confidence * 100)}% confidence
                </span>
              </div>
            </div>
          </div>

          {/* AI Reasoning */}
          <div className="rounded-lg border border-slate-200 bg-slate-50/60 p-3.5">
            <div className="flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-wide text-slate-500">
              <Bot className="h-3.5 w-3.5 text-indigo-500" />
              AI Reasoning ({suggestion.strategyUsed})
            </div>
            <p className="mt-1 text-xs leading-relaxed text-slate-700">
              {suggestion.reasoning}
            </p>
          </div>

          {/* Editable Final Price */}
          <div>
            <div className="flex items-center justify-between">
              <label
                htmlFor="approvedPriceInput"
                className="block text-xs font-bold uppercase tracking-wide text-slate-700"
              >
                Merchant Final Approved Price ($)
              </label>
              <span
                className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                  isEdited
                    ? 'bg-amber-100 text-amber-800'
                    : 'bg-emerald-100 text-emerald-800'
                }`}
              >
                {isEdited ? 'Merchant Override' : 'Matches AI Price'}
              </span>
            </div>

            <div className="relative mt-1.5">
              <span className="pointer-events-none absolute inset-y-0 left-3 flex items-center text-sm font-bold text-slate-400">
                $
              </span>
              <input
                id="approvedPriceInput"
                type="number"
                step="0.01"
                min="0.01"
                disabled={submitting}
                value={priceInput}
                onChange={(e) => {
                  setPriceInput(e.target.value);
                  setConfirming(false);
                  setApiError(null);
                }}
                className={`w-full rounded-lg border py-2.5 pl-7 pr-4 text-base font-bold focus:outline-none ${
                  validationError
                    ? 'border-rose-400 bg-rose-50/30 text-rose-900 focus:border-rose-500'
                    : isEdited
                    ? 'border-amber-400 bg-amber-50/20 text-slate-900 focus:border-amber-500'
                    : 'border-slate-300 bg-white text-slate-900 focus:border-indigo-500'
                }`}
              />
            </div>

            {validationError && (
              <p className="mt-1.5 flex items-center gap-1.5 text-xs font-medium text-rose-600">
                <AlertCircle className="h-3.5 w-3.5 shrink-0" />
                {validationError}
              </p>
            )}
          </div>

          {/* Live Dynamic Difference Breakdown */}
          {!validationError && normalizedPrice != null && (
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="rounded-lg border border-slate-200 bg-white p-3">
                <span className="text-[11px] font-semibold uppercase text-slate-400">
                  vs. Current Price (${currentPrice.toFixed(2)})
                </span>
                <p
                  className={`mt-0.5 text-sm font-bold ${
                    diffFromCurrent > 0
                      ? 'text-emerald-700'
                      : diffFromCurrent < 0
                      ? 'text-rose-700'
                      : 'text-slate-700'
                  }`}
                >
                  {diffFromCurrent >= 0 ? '+' : '-'}${Math.abs(diffFromCurrent).toFixed(2)} (
                  {diffFromCurrent >= 0 ? '+' : ''}
                  {pctFromCurrent}%)
                </p>
              </div>

              <div className="rounded-lg border border-amber-200 bg-amber-50/50 p-3">
                <span className="text-[11px] font-semibold uppercase text-amber-700">
                  vs. AI Recommendation (${aiPrice.toFixed(2)})
                </span>
                <p className="mt-0.5 text-sm font-bold text-amber-900">
                  {diffFromAi >= 0 ? '+' : '-'}${Math.abs(diffFromAi).toFixed(2)} (
                  {diffFromAi >= 0 ? '+' : ''}
                  {pctFromAi}%)
                </p>
              </div>
            </div>
          )}

          {apiError && (
            <div className="flex items-center gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs font-medium text-rose-800">
              <AlertCircle className="h-4 w-4 shrink-0 text-rose-600" />
              {apiError}
            </div>
          )}

          {confirming && !validationError ? (
            <div className="rounded-lg border border-emerald-200 bg-emerald-50 p-4">
              <p className="text-xs font-semibold text-emerald-900">
                Confirm publishing <strong>${normalizedPrice?.toFixed(2)}</strong> for{' '}
                <strong>{suggestion.productName}</strong>?
              </p>
              <p className="mt-1 text-xs text-emerald-800">
                Current price ${currentPrice.toFixed(2)} will update to $
                {normalizedPrice?.toFixed(2)}
                {isEdited
                  ? ` (overriding AI suggestion of $${aiPrice.toFixed(2)}).`
                  : ' (matching AI suggestion).'}
              </p>
              <div className="mt-3 flex justify-end gap-2">
                <button
                  type="button"
                  disabled={submitting}
                  onClick={() => setConfirming(false)}
                  className="rounded-lg border border-slate-300 bg-white px-3.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                >
                  Back to Edit
                </button>
                <button
                  type="button"
                  disabled={submitting}
                  onClick={handleSubmitFinal}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-4 py-1.5 text-xs font-semibold text-white shadow-sm hover:bg-emerald-700 disabled:opacity-50"
                >
                  <Check className="h-3.5 w-3.5" />
                  {submitting ? 'Publishing...' : `Confirm & Publish $${normalizedPrice?.toFixed(2)}`}
                </button>
              </div>
            </div>
          ) : (
            <div className="flex justify-end gap-2 border-t border-slate-100 pt-3">
              <button
                type="button"
                disabled={submitting}
                onClick={onClose}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={!!validationError || submitting}
                className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 text-xs font-semibold text-white shadow-sm hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-50"
              >
                <Check className="h-3.5 w-3.5" />
                Review &amp; Accept
              </button>
            </div>
          )}
        </form>
      </div>
    </div>
  );
}
