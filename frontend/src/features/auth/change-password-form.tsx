"use client";

import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api-error";
import { changePassword } from "@/services/auth-service";

export function ChangePasswordForm() {
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isComplete, setIsComplete] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    setIsComplete(false);
    if (newPassword !== confirmation) {
      setError(new ApiError({ message: "Mật khẩu nhập lại chưa khớp.", code: "PASSWORD_CONFIRMATION_MISMATCH" }));
      return;
    }
    setIsSubmitting(true);
    try {
      await changePassword(currentPassword, newPassword);
      setCurrentPassword("");
      setNewPassword("");
      setConfirmation("");
      setIsComplete(true);
    } catch (reason) {
      if (reason instanceof ApiError && reason.status === 400 && !reason.problem?.detail) {
        setError(new ApiError({ message: "Mật khẩu hiện tại chưa đúng hoặc mật khẩu mới chưa đáp ứng yêu cầu.", status: 400, code: reason.code, traceId: reason.traceId }));
      } else {
        setError(reason);
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Card className="mt-3 p-4">
      <form className="space-y-4" onSubmit={handleSubmit}>
        <div>
          <label className="mb-2 block text-sm font-semibold" htmlFor="current-password">Mật khẩu hiện tại</label>
          <Input id="current-password" type="password" autoComplete="current-password" required value={currentPassword} onChange={(event) => setCurrentPassword(event.target.value)} disabled={isSubmitting} />
        </div>
        <div>
          <label className="mb-2 block text-sm font-semibold" htmlFor="new-password">Mật khẩu mới</label>
          <Input id="new-password" type="password" autoComplete="new-password" minLength={8} required value={newPassword} onChange={(event) => setNewPassword(event.target.value)} disabled={isSubmitting} />
          <p className="mt-1 text-xs text-muted">Ít nhất 8 ký tự và không trùng mật khẩu hiện tại.</p>
        </div>
        <div>
          <label className="mb-2 block text-sm font-semibold" htmlFor="password-confirmation">Nhập lại mật khẩu mới</label>
          <Input id="password-confirmation" type="password" autoComplete="new-password" minLength={8} required value={confirmation} onChange={(event) => setConfirmation(event.target.value)} disabled={isSubmitting} />
        </div>
        {error ? <ErrorNotice error={error} /> : null}
        {isComplete ? <Alert tone="success">Đã đổi mật khẩu. Các phiên đăng nhập khác đã được thu hồi.</Alert> : null}
        <Button type="submit" icon="key" className="w-full" disabled={isSubmitting}>{isSubmitting ? "Đang đổi…" : "Đổi mật khẩu"}</Button>
      </form>
    </Card>
  );
}
