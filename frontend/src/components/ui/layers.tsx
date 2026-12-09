"use client";

import Link from "next/link";
import { type ComponentProps, type MouseEvent, type ReactNode, useState } from "react";

import { Button, IconButton } from "./button";
import { Dialog } from "./dialog";
import type { IconName } from "./icon";

/** Nút mở thêm một ngăn để thêm hoặc sửa; đóng lại là về đúng chỗ cũ. `iconOnly` cho thao tác phụ. */
export function ActionLayer({ label, icon, title, variant = "secondary", iconOnly = false, children }: {
  label: string;
  icon: IconName;
  title?: ReactNode;
  variant?: "primary" | "secondary" | "danger" | "ghost";
  iconOnly?: boolean;
  children: (close: () => void) => ReactNode;
}) {
  const [isOpen, setIsOpen] = useState(false);
  return (
    <>
      {iconOnly
        ? <IconButton icon={icon} label={label} onClick={() => setIsOpen(true)} />
        : <Button variant={variant} size="sm" icon={icon} onClick={() => setIsOpen(true)}>{label}</Button>}
      {isOpen ? <Dialog title={title ?? label} onClose={() => setIsOpen(false)}>{children(() => setIsOpen(false))}</Dialog> : null}
    </>
  );
}

/** Tên của một dòng: bấm thường mở ngăn ngay trên danh sách, Ctrl hoặc ⌘ bấm vẫn mở trang riêng. */
export function DrawerLink({ onOpen, ...props }: ComponentProps<typeof Link> & { onOpen: () => void }) {
  return (
    <Link
      {...props}
      onClick={(event) => {
        if (event.metaKey || event.ctrlKey || event.shiftKey || event.button !== 0) return;
        event.preventDefault();
        onOpen();
      }}
    />
  );
}

/** Bấm chỗ trống của dòng cũng mở; bấm vào nút, ô nhập hay đang bôi chữ thì thôi. */
export function rowOpen(open: () => void) {
  return (event: MouseEvent<HTMLElement>) => {
    const target = event.target as Element;
    if (target.closest("a, button, input, select, textarea, label, .ui-row-menu")) return;
    // Hộp nổi mở từ trong dòng vẫn đẩy sự kiện lên dòng. Dòng nằm sẵn trong một ngăn thì vẫn mở bình thường.
    const dialog = target.closest("dialog");
    if (dialog && event.currentTarget.contains(dialog)) return;
    if (window.getSelection()?.toString()) return;
    open();
  };
}
