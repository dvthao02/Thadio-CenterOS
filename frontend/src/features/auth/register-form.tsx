"use client";

import Link from "next/link";
import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { submitRegistration } from "@/services/registration-service";

const EMPTY = { centerName: "", contactName: "", phone: "", email: "", note: "" };

export function RegisterForm() {
  const [values, setValues] = useState(EMPTY);
  const [error, setError] = useState<unknown>();
  const [isSending, setIsSending] = useState(false);
  const [isSent, setIsSent] = useState(false);

  const set = (name: keyof typeof EMPTY) => (event: { target: { value: string } }) => setValues((old) => ({ ...old, [name]: event.target.value }));

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsSending(true);
    setError(undefined);
    try {
      await submitRegistration({
        centerName: values.centerName.trim(),
        contactName: values.contactName.trim(),
        phone: values.phone.trim(),
        ...(values.email.trim() ? { email: values.email.trim() } : {}),
        ...(values.note.trim() ? { note: values.note.trim() } : {}),
      });
      setIsSent(true);
    } catch (reason) {
      setError(reason);
    } finally {
      setIsSending(false);
    }
  }

  if (isSent) {
    return (
      <div className="space-y-4">
        <Alert tone="success">Đã nhận đăng ký. ClassOS sẽ liên hệ qua số bạn để lại. Hiện chưa có tài khoản nào được tạo.</Alert>
        <Link className="ui-link" href="/login">Về trang đăng nhập</Link>
      </div>
    );
  }

  return (
    <form className="space-y-4" onSubmit={handleSubmit}>
      <div><label htmlFor="centerName" className="mb-1 block text-sm font-semibold">Tên trung tâm hoặc lớp</label><Input id="centerName" required maxLength={100} value={values.centerName} onChange={set("centerName")} disabled={isSending} /></div>
      <div><label htmlFor="contactName" className="mb-1 block text-sm font-semibold">Tên của bạn</label><Input id="contactName" required maxLength={100} autoComplete="name" value={values.contactName} onChange={set("contactName")} disabled={isSending} /></div>
      <div><label htmlFor="phone" className="mb-1 block text-sm font-semibold">Số di động</label><Input id="phone" required maxLength={30} type="tel" autoComplete="tel" value={values.phone} onChange={set("phone")} disabled={isSending} /></div>
      <div><label htmlFor="email" className="mb-1 block text-sm font-semibold">Email (không bắt buộc)</label><Input id="email" maxLength={254} type="email" autoComplete="email" value={values.email} onChange={set("email")} disabled={isSending} /></div>
      <div><label htmlFor="note" className="mb-1 block text-sm font-semibold">Bạn dạy gì, bao nhiêu học viên (không bắt buộc)</label><textarea id="note" maxLength={500} className="h-24 w-full" value={values.note} onChange={set("note")} disabled={isSending} /></div>
      <p className="text-sm text-muted">ClassOS chỉ dùng thông tin này để liên hệ về việc dùng thử. Đừng ghi thông tin học viên.</p>
      {error ? <ErrorNotice error={error} /> : null}
      <Button type="submit" icon="send" disabled={isSending}>{isSending ? "Đang gửi…" : "Gửi đăng ký"}</Button>
      <p className="text-sm"><Link className="ui-link" href="/login">Đã có tài khoản? Đăng nhập</Link></p>
    </form>
  );
}
