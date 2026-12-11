"use client";

import { type ReactNode, useEffect, useId, useRef } from "react";

import { IconButton, IconLink } from "./button";

/**
 * Hộp nổi dùng <dialog> của trình duyệt (tự giữ focus trong hộp, Esc để đóng lớp trên cùng).
 * `side` là ngăn trượt bên phải để xem và nhập liệu; `center` là hộp xác nhận. Cha chỉ render khi đang mở.
 * Ngăn mở trên ngăn khác che lớp dưới để người dùng chỉ tập trung vào một tác vụ. `fullHref` là trang riêng của bản ghi đang xem.
 */
export function Dialog({ title, onClose, variant = "side", size, fullHref, children }: {
  title: ReactNode;
  onClose: () => void;
  variant?: "side" | "center";
  size?: "wide";
  fullHref?: string;
  children: ReactNode;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    const opener = document.activeElement as HTMLElement | null;
    dialog.dataset.depth = String(Math.min(2, document.querySelectorAll("dialog[open]").length));
    // Môi trường test (jsdom) không có showModal.
    if (typeof dialog.showModal === "function") dialog.showModal();
    else dialog.setAttribute("open", "");
    // Trình duyệt tự đưa focus vào nút đầu tiên trên thanh tiêu đề; Enter lúc đó sẽ rời trang ngoài ý muốn.
    if (document.activeElement?.closest(".ui-dialog__head")) dialog.focus();
    return () => {
      if (typeof dialog.close === "function") dialog.close();
      else dialog.removeAttribute("open");
      opener?.focus();
    };
  }, []);

  return (
    <dialog
      ref={ref}
      tabIndex={-1}
      className={`ui-dialog ui-dialog--${variant}${size === "wide" ? " ui-dialog--wide" : ""}`}
      aria-labelledby={titleId}
      onCancel={(event) => {
        // React cho sự kiện của lớp trong nổi lên lớp ngoài: chỉ đóng đúng lớp được bấm Esc.
        if (event.target !== event.currentTarget) return;
        event.preventDefault();
        onClose();
      }}
    >
      <div className="ui-dialog__head">
        <h2 id={titleId}>{title}</h2>
        <span className="flex items-center gap-1">
          {fullHref ? <IconLink icon="external" label="Mở trang riêng" href={fullHref} /> : null}
          <IconButton icon="close" label="Đóng" onClick={onClose} />
        </span>
      </div>
      <div className="ui-dialog__body">{children}</div>
    </dialog>
  );
}
