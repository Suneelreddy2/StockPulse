import React from 'react';
import { Cpu, Sparkles, ShieldCheck, CheckCircle2, AlertCircle } from 'lucide-react';

export default function StrategySettingsPage({ strategyStatus, onSwitchStrategy, actionLoading }) {
  const active = strategyStatus?.activeStrategy;

  const cards = [
    {
      mode: 'RULE_BASED',
      title: 'Deterministic Rule-Based Engine',
      icon: Cpu,
      description:
        'Fast, zero-dependency baseline: +10% price protection when stock < reorder threshold, +5% when demand velocity > 2x category average, and target buffer replenishment of 3x threshold.',
      badge: 'Offline / Zero-Key Ready',
    },
    {
      mode: 'AI_POWERED',
      title: 'AI Commerce Advisor (Gemini / LLM)',
      icon: Sparkles,
      description:
        'Uses tailored Inventory-Low and Demand-Spike prompts via LLMGateway to weigh scarcity vs clearance tradeoffs, elasticity, and stock runway. Automatically falls back to Rule-Based on timeout or error.',
      badge: 'Resilient Auto-Fallback',
    },
  ];

  return (
    <div className="max-w-4xl space-y-6">
      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="text-lg font-bold text-slate-900">
              Runtime Commerce Strategy Settings
            </h2>
            <p className="mt-1 text-sm text-slate-500">
              Switch pricing and replenishment intelligence at runtime without restarting Spring Boot.
              Both on-demand API calls and async agentic triggers use the active strategy immediately.
            </p>
          </div>
          <div className="rounded-lg border border-indigo-200 bg-indigo-50 px-4 py-2 text-right">
            <span className="block text-[11px] font-semibold uppercase tracking-wider text-indigo-500">
              Active Strategy
            </span>
            <span className="text-sm font-bold text-indigo-900">{active || 'Loading...'}</span>
          </div>
        </div>

        <div className="mt-6 grid grid-cols-1 gap-4 md:grid-cols-2">
          {cards.map((card) => {
            const Icon = card.icon;
            const isSelected = active === card.mode;
            return (
              <div
                key={card.mode}
                className={`flex flex-col justify-between rounded-xl border-2 p-5 transition-all ${
                  isSelected
                    ? 'border-indigo-600 bg-indigo-50/40 shadow-sm'
                    : 'border-slate-200 bg-white hover:border-slate-300'
                }`}
              >
                <div>
                  <div className="flex items-center justify-between">
                    <div
                      className={`rounded-lg p-2.5 ${
                        isSelected
                          ? 'bg-indigo-600 text-white'
                          : 'bg-slate-100 text-slate-600'
                      }`}
                    >
                      <Icon className="h-5 w-5" />
                    </div>
                    <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-600">
                      {card.badge}
                    </span>
                  </div>

                  <h3 className="mt-4 text-base font-bold text-slate-900">{card.title}</h3>
                  <p className="mt-2 text-sm leading-relaxed text-slate-600">{card.description}</p>
                </div>

                <div className="mt-5">
                  <button
                    disabled={isSelected || actionLoading === `strategy-${card.mode}`}
                    onClick={() => onSwitchStrategy(card.mode)}
                    className={`w-full rounded-lg px-4 py-2.5 text-sm font-semibold transition-colors ${
                      isSelected
                        ? 'cursor-default bg-indigo-600 text-white'
                        : 'border border-slate-300 bg-white text-slate-800 hover:bg-slate-50'
                    }`}
                  >
                    {isSelected
                      ? 'Currently Active'
                      : actionLoading === `strategy-${card.mode}`
                      ? 'Switching...'
                      : `Activate ${card.mode}`}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-center gap-2">
          <ShieldCheck className="h-5 w-5 text-slate-700" />
          <h3 className="text-base font-semibold text-slate-900">LLM Gateway Diagnostics</h3>
        </div>
        <div className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-3">
          <div className="rounded-lg bg-slate-50 p-3.5">
            <span className="text-xs font-semibold uppercase text-slate-400">Provider</span>
            <p className="mt-1 text-sm font-bold text-slate-800">
              {strategyStatus?.llmProvider || 'gemini'}
            </p>
          </div>
          <div className="rounded-lg bg-slate-50 p-3.5">
            <span className="text-xs font-semibold uppercase text-slate-400">Model</span>
            <p className="mt-1 text-sm font-bold text-slate-800">
              {strategyStatus?.llmModel || 'gemini-2.5-flash'}
            </p>
          </div>
          <div className="rounded-lg bg-slate-50 p-3.5">
            <span className="text-xs font-semibold uppercase text-slate-400">
              API Key (LLM_API_KEY)
            </span>
            <div className="mt-1 flex items-center gap-1.5 text-sm font-bold">
              {strategyStatus?.llmApiKeyConfigured ? (
                <>
                  <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                  <span className="text-emerald-700">Configured</span>
                </>
              ) : (
                <>
                  <AlertCircle className="h-4 w-4 text-amber-600" />
                  <span className="text-amber-700">Not Set (Rule Fallback Active)</span>
                </>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
