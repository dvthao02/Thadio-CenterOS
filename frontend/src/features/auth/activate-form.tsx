"use client";

import Link from "next/link";
import { type FormEvent, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, buttonClass } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api-error";
import { redeemPasswordLink } from "@/services/auth-service";

export function ActivateForm() {
  // undefined = chưa đọc địa chỉ; chuỗi rỗng = không có token.
  const [token, setToken] = useState<string>();
  const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isDone, setIsDone] = useState(false);

  useEffect(() => {
    // Token nằm sau dấu # nên trình duyệt không gửi nó lên máy chủ; đọc xong xóa khỏi thanh địa chỉ.
    const timer = setTimeout(() => {
      const value = new URLSearchParams(window.location.hash.slice(1)).get("token") ?? "";
      if (value) window.history.replaceState(null, "", window.location.pathname);
      setToken(value);
    }, 0);
    return () => clearTimeout(timer);
  }, []);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    if (password !== confirmation) {
      setError(new ApiError({ message: "Mật khẩu nhập lại chưa khớp.", code: "PASSWORD_CONFIRMATION_MISMATCH" }));
      return;
    }
    setIsSubmitting(true);
    try {
      await redeemPasswordLink(token ?? "", password);
      setIsDone(true);
    } catch (reason) {
      setError(reason);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (token === undefined) return null;
  if (isDone) {
    return (
      <>
        <Alert tone="success">Đã đặt mật khẩu. Các phiên đăng nhập cũ đã được thu hồi.</Alert>
        <Link href="/login" className={`${buttonClass()} mt-4`}>Đăng nhập</Link>
      </>
    );
  }
  if (!token) return <Alert tone="danger">Địa chỉ này thiếu mã. Hãy mở đúng link bạn được gửi, hoặc xin link mới.</Alert>;

  return (
    <form className="space-y-4" onSubmit={handleSubmit}>
      <div>
        <label className="mb-2 block text-sm font-semibold" htmlFor="activate-password">Mật khẩu mới</label>
        <Input id="activate-password" type="password" autoComplete="new-password" minLength={8} required value={password} onChange={(event) => setPassword(event.target.value)} disabled={isSubmitting} />
        <p className="mt-1 text-xs text-muted">Ít nhất 8 ký tự.</p>
      </div>
      <div>
        <label className="mb-2 block text-sm font-semibold" htmlFor="activate-confirmation">Nhập lại mật khẩu mới</label>
        <Input id="activate-confirmation" type="password" autoComplete="new-password" minLength={8} required value={confirmation} onChange={(event) => setConfirmation(event.target.value)} disabled={isSubmitting} />
      </div>
      {error ? <ErrorNotice error={error} /> : null}
      <Button type="submit" icon="key" className="w-full" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Đặt mật khẩu"}</Button>
    </form>
  );
}
