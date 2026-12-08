"use client";

import { type ReactNode, useEffect, useId, useRef } from "react";

import { Button } from "./button";

/**
 * Hộp nổi dùng <dialog> của trình duyệt (tự giữ focus trong hộp, Esc để đóng).
 * `side` là ngăn trượt bên phải để xem nhanh và nhập liệu; `center` là hộp xác nhận. Cha chỉ render khi đang mở.
 */
export function Dialog({ title, onClose, variant = "side", children }: {
  title: ReactNode;
  onClose: () => void;
  variant?: "side" | "center";
  children: ReactNode;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    const opener = document.activeElement as HTMLElement | null;
    // Môi trường test (jsdom) không có showModal.
    if (typeof dialog.showModal === "function") dialog.showModal();
    else dialog.setAttribute("open", "");
    return () => {
      if (typeof dialog.close === "function") dialog.close();
      else dialog.removeAttribute("open");
      opener?.focus();
    };
  }, []);

  return (
    <dialog ref={ref} className={`ui-dialog ui-dialog--${variant}`} aria-labelledby={titleId} onCancel={(event) => { event.preventDefault(); onClose(); }}>
      <div className="ui-dialog__head">
        <h2 id={titleId}>{title}</h2>
        <Button variant="ghost" size="sm" onClick={onClose}>Đóng</Button>
      </div>
      <div className="ui-dialog__body">{children}</div>
    </dialog>
  );
}
