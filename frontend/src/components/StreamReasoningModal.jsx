import React from 'react';
import { Sparkles, X, CheckCircle2 } from 'lucide-react';
import { DirectionBadge } from './StatusBadge';

export default function StreamReasoningModal({ streamState, onClose }) {
  if (!streamState.open) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-xl rounded-xl bg-white shadow-xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div className="flex items-center gap-2">
            <Sparkles className="h-5 w-5 text-indigo-600" />
            <div>
              <h3 className="text-base font-semibold text-slate-900">
                Live AI Pricing Reasoning Stream
              </h3>
              <p className="text-xs text-slate-500">{streamState.productName}</p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="rounded p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="space-y-4 p-6">
          <div className="rounded-lg bg-slate-50 p-3 text-xs font-medium text-slate-600">
            {streamState.status || 'Connecting to SSE stream...'}
          </div>

          <div className="min-h-[110px] rounded-lg border border-slate-200 bg-navy-900 p-4 font-mono text-sm leading-relaxed text-slate-100">
            {streamState.tokens || (
              <span className="text-slate-400">Waiting for reasoning tokens...</span>
            )}
            {streamState.streaming && (
              <span className="ml-1 inline-block h-4 w-2 animate-pulse bg-indigo-400 align-middle" />
            )}
          </div>

          {streamState.result && (
            <div className="rounded-lg border border-emerald-200 bg-emerald-50 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="flex items-center gap-1.5 text-sm font-semibold text-emerald-800">
                  <CheckCircle2 className="h-4 w-4" />
                  Suggestion Queued for Approval
                </span>
                <DirectionBadge direction={streamState.result.direction} />
              </div>
              <div className="mt-2 flex items-baseline gap-4 text-sm text-emerald-900">
                <span>
                  Current: <strong>${Number(streamState.result.currentPrice).toFixed(2)}</strong>
                </span>
                <span>
                  Recommended:{' '}
                  <strong>${Number(streamState.result.recommendedPrice).toFixed(2)}</strong>
                </span>
                <span>
                  Confidence: <strong>{Math.round(streamState.result.confidence * 100)}%</strong>
                </span>
              </div>
            </div>
          )}

          {streamState.error && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">
              {streamState.error}
            </div>
          )}

          <div className="flex justify-end">
            <button
              onClick={onClose}
              className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-800"
            >
              Close
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
