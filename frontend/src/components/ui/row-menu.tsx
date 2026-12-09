"use client";

import Link from "next/link";
import { type CSSProperties, useEffect, useRef, useState } from "react";

import { buttonClass } from "./button";
import { Icon, type IconName } from "./icon";

export type RowMenuItem = { label: string; icon?: IconName } & ({ href: string; onSelect?: never } | { href?: never; onSelect: () => void });

/** Nút ⋯ chứa các việc phụ của một dòng, để mỗi dòng chỉ còn một nút chính. `label` nói rõ menu của dòng nào. */
export function RowMenu({ label, items }: { label: string; items: Array<RowMenuItem | false | null | undefined> }) {
  const [position, setPosition] = useState<CSSProperties>();
  const root = useRef<HTMLSpanElement>(null);
  const visible = items.filter((item): item is RowMenuItem => Boolean(item));
  const isOpen = position !== undefined;

  useEffect(() => {
    if (!isOpen) return;
    const close = () => setPosition(undefined);
    const onPointer = (event: Event) => { if (!root.current?.contains(event.target as Node)) close(); };
    const onKey = (event: KeyboardEvent) => {
      if (event.key !== "Escape") return;
      // Đang ở trong một ngăn thì Esc chỉ đóng menu, không đóng ngăn.
      event.preventDefault();
      close();
      root.current?.querySelector("button")?.focus();
    };
    document.addEventListener("pointerdown", onPointer);
    document.addEventListener("keydown", onKey);
    // Menu đặt cố định theo màn hình (bảng cuộn ngang sẽ cắt mất nếu đặt trong ô), nên cuộn trang thì đóng lại.
    window.addEventListener("scroll", close, true);
    window.addEventListener("resize", close);
    return () => {
      document.removeEventListener("pointerdown", onPointer);
      document.removeEventListener("keydown", onKey);
      window.removeEventListener("scroll", close, true);
      window.removeEventListener("resize", close);
    };
  }, [isOpen]);

  if (!visible.length) return null;

  return (
    <span ref={root} className="inline-block">
      <button
        type="button"
        className={buttonClass("ghost", "sm", "ui-button--icon")}
        aria-label={label}
        title={label}
        aria-expanded={isOpen}
        onClick={(event) => {
          if (isOpen) return setPosition(undefined);
          const box = event.currentTarget.getBoundingClientRect();
          setPosition({ top: box.bottom + 4, right: Math.max(8, window.innerWidth - box.right) });
        }}
      >
        <Icon name="more" />
      </button>
      {isOpen ? (
        <span className="ui-row-menu" style={position}>
          {visible.map((item) => item.href !== undefined
            ? <Link key={item.label} href={item.href} onClick={() => setPosition(undefined)}>{item.icon ? <Icon name={item.icon} /> : null}{item.label}</Link>
            : <button key={item.label} type="button" onClick={() => { setPosition(undefined); item.onSelect(); }}>{item.icon ? <Icon name={item.icon} /> : null}{item.label}</button>)}
        </span>
      ) : null}
    </span>
  );
}
