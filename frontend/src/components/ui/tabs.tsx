"use client";

import type { KeyboardEvent } from "react";

export interface TabItem<T extends string> {
  id: T;
  label: string;
}

/** Thanh tab theo mẫu ARIA: mũi tên trái/phải để chuyển. Cha render nội dung của tab đang chọn. */
export function Tabs<T extends string>({ label, items, active, onChange }: { label: string; items: TabItem<T>[]; active: T; onChange: (id: T) => void }) {
  function move(event: KeyboardEvent<HTMLDivElement>) {
    const step = event.key === "ArrowRight" ? 1 : event.key === "ArrowLeft" ? -1 : 0;
    if (!step) return;
    const index = items.findIndex((item) => item.id === active);
    const next = items[(index + step + items.length) % items.length];
    onChange(next.id);
    event.currentTarget.querySelector<HTMLButtonElement>(`[data-tab="${next.id}"]`)?.focus();
  }

  return (
    <div className="ui-tabs" role="tablist" aria-label={label} onKeyDown={move}>
      {items.map((item) => (
        <button key={item.id} type="button" role="tab" data-tab={item.id} aria-selected={item.id === active} tabIndex={item.id === active ? 0 : -1} className="ui-tab" onClick={() => onChange(item.id)}>
          {item.label}
        </button>
      ))}
    </div>
  );
}
