import React from 'react';
import { TrendingUp, TrendingDown, Minus, AlertTriangle, Zap, Hand, Clock } from 'lucide-react';

export function ProductStatusBadge({ status }) {
  const styles = {
    ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    PRICE_REVIEW_PENDING: 'bg-amber-50 text-amber-700 border-amber-200',
    OUT_OF_STOCK: 'bg-rose-50 text-rose-700 border-rose-200',
  };
  const labels = {
    ACTIVE: 'ACTIVE',
    PRICE_REVIEW_PENDING: 'PRICE REVIEW',
    OUT_OF_STOCK: 'OUT OF STOCK',
  };
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
        styles[status] || 'bg-slate-100 text-slate-700 border-slate-200'
      }`}
    >
      {labels[status] || status}
    </span>
  );
}

export function TriggerReasonBadge({ reason }) {
  const config = {
    INVENTORY_LOW: {
      cls: 'bg-rose-50 text-rose-700 border-rose-200',
      icon: AlertTriangle,
      label: 'AUTO: INVENTORY LOW',
    },
    DEMAND_SPIKE: {
      cls: 'bg-violet-50 text-violet-700 border-violet-200',
      icon: Zap,
      label: 'AUTO: DEMAND SPIKE',
    },
    MANUAL: {
      cls: 'bg-sky-50 text-sky-700 border-sky-200',
      icon: Hand,
      label: 'MANUAL REQUEST',
    },
    INITIAL: {
      cls: 'bg-slate-100 text-slate-700 border-slate-200',
      icon: Clock,
      label: 'INITIAL',
    },
  };
  const item = config[reason] || config.INITIAL;
  const Icon = item.icon;
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-xs font-semibold ${item.cls}`}
    >
      <Icon className="h-3 w-3" />
      {item.label}
    </span>
  );
}

export function DirectionBadge({ direction }) {
  const config = {
    INCREASE: {
      cls: 'bg-emerald-50 text-emerald-700 border-emerald-200',
      icon: TrendingUp,
    },
    DECREASE: {
      cls: 'bg-rose-50 text-rose-700 border-rose-200',
      icon: TrendingDown,
    },
    HOLD: {
      cls: 'bg-slate-100 text-slate-700 border-slate-200',
      icon: Minus,
    },
  };
  const item = config[direction] || config.HOLD;
  const Icon = item.icon;
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-md border px-2 py-0.5 text-xs font-semibold ${item.cls}`}
    >
      <Icon className="h-3 w-3" />
      {direction}
    </span>
  );
}

export function SuggestionStatusBadge({ status }) {
  const styles = {
    PENDING: 'bg-amber-50 text-amber-700 border-amber-200',
    ACCEPTED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    REJECTED: 'bg-slate-100 text-slate-600 border-slate-200',
  };
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
        styles[status] || styles.PENDING
      }`}
    >
      {status}
    </span>
  );
}
