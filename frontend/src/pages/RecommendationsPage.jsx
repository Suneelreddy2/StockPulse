import React, { useState } from 'react';
import {
  Check,
  X,
  DollarSign,
  PackageCheck,
  AlertTriangle,
  Bot,
  Clock,
  Pencil,
} from 'lucide-react';
import {
  DirectionBadge,
  SuggestionStatusBadge,
  TriggerReasonBadge,
} from '../components/StatusBadge';
import EditAcceptPricingModal from '../components/EditAcceptPricingModal';

export default function RecommendationsPage({
  pendingSuggestions,
  allSuggestions,
  onDecidePricing,
  onDecideReorder,
  actionLoading,
}) {
  const [viewMode, setViewMode] = useState('PENDING');
  const [editingSuggestion, setEditingSuggestion] = useState(null);

  const source = viewMode === 'PENDING' ? pendingSuggestions : allSuggestions;
  const pricingList = source?.pricingSuggestions || [];
  const reorderList = source?.reorderSuggestions || [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <div>
          <h2 className="text-base font-semibold text-slate-900">
            Merchandising Approval Queue
          </h2>
          <p className="text-xs text-slate-500">
            Auto-triggered and manual AI recommendations. Nothing takes effect until approved.
          </p>
        </div>
        <div className="inline-flex rounded-lg border border-slate-200 bg-slate-100 p-1">
          <button
            onClick={() => setViewMode('PENDING')}
            className={`rounded-md px-3 py-1.5 text-xs font-semibold transition-colors ${
              viewMode === 'PENDING'
                ? 'bg-white text-slate-900 shadow-sm'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Pending Review ({(pendingSuggestions?.pricingSuggestions?.length || 0) + (pendingSuggestions?.reorderSuggestions?.length || 0)})
          </button>
          <button
            onClick={() => setViewMode('ALL')}
            className={`rounded-md px-3 py-1.5 text-xs font-semibold transition-colors ${
              viewMode === 'ALL'
                ? 'bg-white text-slate-900 shadow-sm'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Full History
          </button>
        </div>
      </div>

      {/* Pricing Suggestions */}
      <section className="space-y-3">
        <div className="flex items-center gap-2">
          <DollarSign className="h-5 w-5 text-indigo-600" />
          <h3 className="text-sm font-bold uppercase tracking-wider text-slate-700">
            Dynamic Pricing Suggestions ({pricingList.length})
          </h3>
        </div>

        {pricingList.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
            No pricing suggestions in this view.
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
            {pricingList.map((item) => {
              const delta = Number(item.recommendedPrice) - Number(item.currentPrice);
              const pct =
                item.currentPrice > 0
                  ? ((delta / Number(item.currentPrice)) * 100).toFixed(1)
                  : '0.0';

              return (
                <div
                  key={item.id}
                  className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
                >
                  <div>
                    <div className="flex flex-wrap items-start justify-between gap-2">
                      <div>
                        <div className="flex items-center gap-2">
                          <span className="text-base font-bold text-slate-900">
                            {item.productName}
                          </span>
                          <span className="font-mono text-xs text-slate-400">
                            {item.productId}
                          </span>
                        </div>
                        <p className="text-xs text-slate-500">
                          {item.productSku} · {item.productCategory}
                        </p>
                      </div>
                      <div className="flex flex-wrap items-center gap-1.5">
                        <TriggerReasonBadge reason={item.triggerReason} />
                        <SuggestionStatusBadge status={item.status} />
                      </div>
                    </div>

                    {item.flaggedForReview && (
                      <div className="mt-3 flex items-center gap-2 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs font-semibold text-amber-800">
                        <AlertTriangle className="h-4 w-4 shrink-0" />
                        Large price adjustment flagged for senior merchandiser verification.
                      </div>
                    )}

                    <div className="mt-4 grid grid-cols-3 gap-3 rounded-lg bg-slate-50 p-3">
                      <div>
                        <p className="text-[11px] font-semibold uppercase text-slate-400">
                          Current Price
                        </p>
                        <p className="mt-0.5 text-lg font-bold text-slate-700">
                          ${Number(item.currentPrice).toFixed(2)}
                        </p>
                      </div>
                      <div>
                        <p className="text-[11px] font-semibold uppercase text-slate-400">
                          AI Recommended
                        </p>
                        <div className="mt-0.5 flex items-baseline gap-1.5">
                          <span className="text-lg font-bold text-indigo-600">
                            ${Number(item.recommendedPrice).toFixed(2)}
                          </span>
                          <span className="text-xs font-semibold text-slate-500">
                            ({delta >= 0 ? '+' : ''}
                            {pct}%)
                          </span>
                        </div>
                      </div>
                      <div>
                        <p className="text-[11px] font-semibold uppercase text-slate-400">
                          Direction &amp; Conf.
                        </p>
                        <div className="mt-1 flex items-center gap-2">
                          <DirectionBadge direction={item.direction} />
                          <span className="text-xs font-bold text-slate-700">
                            {Math.round(item.confidence * 100)}%
                          </span>
                        </div>
                      </div>
                    </div>

                    {item.status === 'ACCEPTED' && item.merchantApprovedPrice != null && (
                      <div className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-emerald-200 bg-emerald-50/70 px-3.5 py-2 text-xs">
                        <span className="font-semibold text-emerald-900">
                          Approved Price Published:{' '}
                          <strong className="text-sm">
                            ${Number(item.merchantApprovedPrice).toFixed(2)}
                          </strong>
                        </span>
                        {Math.abs(
                          Number(item.merchantApprovedPrice) - Number(item.recommendedPrice)
                        ) >= 0.005 ? (
                          <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-[11px] font-semibold text-amber-800">
                            Merchant Edited (AI: ${Number(item.recommendedPrice).toFixed(2)})
                          </span>
                        ) : (
                          <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-[11px] font-semibold text-emerald-800">
                            Accepted AI Price
                          </span>
                        )}
                      </div>
                    )}

                    <div className="mt-3 rounded-lg border border-slate-100 bg-slate-50/60 p-3">
                      <div className="flex items-center justify-between text-[11px] font-semibold uppercase tracking-wide text-slate-400">
                        <span className="flex items-center gap-1">
                          <Bot className="h-3.5 w-3.5 text-indigo-500" />
                          Advisor Reasoning ({item.strategyUsed})
                        </span>
                        <span className="flex items-center gap-1 font-normal normal-case">
                          <Clock className="h-3 w-3" />
                          {new Date(item.createdAt).toLocaleString()}
                        </span>
                      </div>
                      <p className="mt-1.5 text-sm leading-relaxed text-slate-700">
                        {item.reasoning}
                      </p>
                    </div>
                  </div>

                  {item.status === 'PENDING' && (
                    <div className="mt-4 flex flex-wrap items-center justify-end gap-2 border-t border-slate-100 pt-3">
                      <button
                        disabled={actionLoading === `pricing-${item.id}`}
                        onClick={() => onDecidePricing(item.id, 'REJECTED')}
                        className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                      >
                        <X className="h-3.5 w-3.5" />
                        Reject
                      </button>
                      <button
                        disabled={actionLoading === `pricing-${item.id}`}
                        onClick={() => setEditingSuggestion(item)}
                        className="inline-flex items-center gap-1.5 rounded-lg border border-indigo-300 bg-indigo-50 px-3.5 py-2 text-xs font-semibold text-indigo-700 hover:bg-indigo-100 disabled:opacity-50"
                      >
                        <Pencil className="h-3.5 w-3.5" />
                        Edit &amp; Accept
                      </button>
                      <button
                        disabled={actionLoading === `pricing-${item.id}`}
                        onClick={() => onDecidePricing(item.id, 'ACCEPTED')}
                        className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-4 py-2 text-xs font-semibold text-white shadow-sm hover:bg-emerald-700 disabled:opacity-50"
                      >
                        <Check className="h-3.5 w-3.5" />
                        Accept AI Price
                      </button>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* Reorder Suggestions */}
      <section className="space-y-3">
        <div className="flex items-center gap-2">
          <PackageCheck className="h-5 w-5 text-emerald-600" />
          <h3 className="text-sm font-bold uppercase tracking-wider text-slate-700">
            Replenishment / Reorder Suggestions ({reorderList.length})
          </h3>
        </div>

        {reorderList.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
            No reorder suggestions in this view.
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
            {reorderList.map((item) => (
              <div
                key={item.id}
                className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
              >
                <div>
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="text-base font-bold text-slate-900">
                          {item.productName}
                        </span>
                        <span className="font-mono text-xs text-slate-400">
                          {item.productId}
                        </span>
                      </div>
                      <p className="text-xs text-slate-500">
                        {item.productSku} · {item.productCategory}
                      </p>
                    </div>
                    <div className="flex flex-wrap items-center gap-1.5">
                      <TriggerReasonBadge reason={item.triggerReason} />
                      <SuggestionStatusBadge status={item.status} />
                    </div>
                  </div>

                  <div className="mt-4 grid grid-cols-3 gap-3 rounded-lg bg-slate-50 p-3">
                    <div>
                      <p className="text-[11px] font-semibold uppercase text-slate-400">
                        Stock at Signal
                      </p>
                      <p className="mt-0.5 text-lg font-bold text-slate-700">
                        {item.currentStock} units
                      </p>
                    </div>
                    <div>
                      <p className="text-[11px] font-semibold uppercase text-slate-400">
                        Recommended Order
                      </p>
                      <p className="mt-0.5 text-lg font-bold text-emerald-600">
                        +{item.recommendedQuantity} units
                      </p>
                    </div>
                    <div>
                      <p className="text-[11px] font-semibold uppercase text-slate-400">
                        Lead Time / Conf.
                      </p>
                      <p className="mt-0.5 text-sm font-bold text-slate-700">
                        {item.suggestedLeadTimeDays}d · {Math.round(item.confidence * 100)}%
                      </p>
                    </div>
                  </div>

                  <div className="mt-3 rounded-lg border border-slate-100 bg-slate-50/60 p-3">
                    <div className="flex items-center justify-between text-[11px] font-semibold uppercase tracking-wide text-slate-400">
                      <span className="flex items-center gap-1">
                        <Bot className="h-3.5 w-3.5 text-emerald-500" />
                        Advisor Reasoning ({item.strategyUsed})
                      </span>
                      <span className="flex items-center gap-1 font-normal normal-case">
                        <Clock className="h-3 w-3" />
                        {new Date(item.createdAt).toLocaleString()}
                      </span>
                    </div>
                    <p className="mt-1.5 text-sm leading-relaxed text-slate-700">
                      {item.reasoning}
                    </p>
                  </div>
                </div>

                {item.status === 'PENDING' && (
                  <div className="mt-4 flex items-center justify-end gap-2 border-t border-slate-100 pt-3">
                    <button
                      disabled={actionLoading === `reorder-${item.id}`}
                      onClick={() => onDecideReorder(item.id, 'REJECTED')}
                      className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                    >
                      <X className="h-3.5 w-3.5" />
                      Reject
                    </button>
                    <button
                      disabled={actionLoading === `reorder-${item.id}`}
                      onClick={() => onDecideReorder(item.id, 'ACCEPTED')}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 text-xs font-semibold text-white shadow-sm hover:bg-indigo-700 disabled:opacity-50"
                    >
                      <Check className="h-3.5 w-3.5" />
                      Accept &amp; Receive Stock
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </section>
      <EditAcceptPricingModal
        suggestion={editingSuggestion}
        onClose={() => setEditingSuggestion(null)}
        onConfirm={onDecidePricing}
        submitting={editingSuggestion ? actionLoading === `pricing-${editingSuggestion.id}` : false}
      />
    </div>
  );
}
