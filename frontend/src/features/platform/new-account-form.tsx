"use client";

import Link from "next/link";
import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { addPlatformAdmin, createAccount, type CreatedAccount } from "@/services/account-service";

import { EMPTY_CONFIRMATION, IdentityFields, toConfirmation } from "./identity-fields";
import { OneTimeLink } from "./one-time-link";

/** Tạo tài khoản thường, hoặc tài khoản quản trị (phải nhập lại mật khẩu). */
export function NewAccountForm({ isAdmin, onDone }: { isAdmin: boolean; onDone: () => void }) {
  const [identifier, setIdentifier] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [confirmation, setConfirmation] = useState(EMPTY_CONFIRMATION);
  const [created, setCreated] = useState<CreatedAccount>();
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(undefined);
    setIsSubmitting(true);
    try {
      const name = displayName.trim();
      setCreated(isAdmin
        ? await addPlatformAdmin({ identifier: identifier.trim(), displayName: name || undefined, confirmation: toConfirmation(confirmation) })
        : await createAccount({ identifier: identifier.trim(), displayName: name }));
      setConfirmation(EMPTY_CONFIRMATION);
      onDone();
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (created) {
    return (
      <Card className="mt-3 p-4">
        <Alert tone="success">
          {isAdmin ? "Đã cấp quyền quản trị cho " : "Đã tạo tài khoản "}
          <Link className="ui-link font-semibold" href={`/platform/accounts/${created.account.id}`}>{created.account.displayName}</Link>.
          {created.passwordLink ? " Gửi link dưới đây để họ tự đặt mật khẩu." : " Họ đăng nhập bằng mật khẩu đang có."}
        </Alert>
        {created.passwordLink ? <OneTimeLink link={created.passwordLink} name={created.account.displayName} /> : null}
      </Card>
    );
  }

  return (
    <Card className="mt-3 p-4">
      <form onSubmit={submit} aria-label={isAdmin ? "Thêm quản trị" : "Tạo tài khoản"}>
        <h2>{isAdmin ? "Thêm quản trị" : "Tạo tài khoản"}</h2>
        {isAdmin ? <Alert className="mt-2" tone="warning">Quản trị làm được mọi việc trên Admin Portal. Dùng email riêng, không dùng tài khoản đang thuộc một trung tâm.</Alert> : null}
        <div className="mt-3 grid gap-3 sm:grid-cols-2">
          <div>
            <label htmlFor="new-identifier" className="mb-1 block text-sm font-semibold">Email hoặc số điện thoại</label>
            <Input id="new-identifier" required maxLength={254} value={identifier} onChange={(event) => setIdentifier(event.target.value)} disabled={isSubmitting} />
          </div>
          <div>
            <label htmlFor="new-name" className="mb-1 block text-sm font-semibold">Tên hiển thị{isAdmin ? " (nếu chưa có tài khoản)" : ""}</label>
            <Input id="new-name" required={!isAdmin} maxLength={200} value={displayName} onChange={(event) => setDisplayName(event.target.value)} disabled={isSubmitting} />
          </div>
        </div>
        {isAdmin ? <IdentityFields id="new-admin" value={confirmation} onChange={setConfirmation} disabled={isSubmitting} /> : null}
        {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
        <div className="mt-3"><Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : isAdmin ? "Cấp quyền quản trị" : "Tạo tài khoản"}</Button></div>
      </form>
    </Card>
  );
}
