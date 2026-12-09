"use client";

import { createContext, type ReactNode, useCallback, useContext, useEffect, useRef, useState } from "react";

type Notify = (message: string) => void;

const ToastContext = createContext<Notify>(() => {});

/** Báo ngắn "đã làm xong" ở góc màn hình. Lỗi và cảnh báo cần đọc kỹ thì vẫn hiện tại chỗ, không dùng cái này. */
export function useToast(): Notify {
  return useContext(ToastContext);
}

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<{ id: number; message: string }[]>([]);
  const nextId = useRef(0);

  const box = useRef<HTMLDivElement>(null);

  // Ngăn đang mở nằm ở lớp trên cùng của trình duyệt: đưa thông báo lên lại để không bị che.
  useEffect(() => {
    const element = box.current;
    if (!element || typeof element.showPopover !== "function") return;
    if (element.matches(":popover-open")) element.hidePopover();
    if (toasts.length) element.showPopover();
  }, [toasts]);

  const notify = useCallback((message: string) => {
    const id = ++nextId.current;
    setToasts((current) => [...current, { id, message }]);
    setTimeout(() => setToasts((current) => current.filter((toast) => toast.id !== id)), 6000);
  }, []);

  return (
    <ToastContext.Provider value={notify}>
      {children}
      <div ref={box} popover="manual" className="ui-toasts" role="status" aria-live="polite">
        {toasts.map((toast) => <p key={toast.id} className="ui-toast">{toast.message}</p>)}
      </div>
    </ToastContext.Provider>
  );
}
