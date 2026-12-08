"use client";

import Link from "next/link";
import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { useToast } from "@/components/ui/toast";
import { addTenantOwner, removeTenantOwner } from "@/services/tenant-service";
import { PLATFORM_OWNER_MANAGE, PLATFORM_USER_READ, PLATFORM_USER_RECOVER } from "@/types/auth";
import type { PasswordLink, TenantDetail, TenantOwner } from "@/types/tenant";

import { EMPTY_CONFIRMATION, IdentityFields, toConfirmation } from "./identity-fields";
import { OneTimeLink } from "./one-time-link";
import { OwnerPasswordLink } from "./owner-password-link";
import { usePlatformPermission } from "./platform-access";

/** Chủ của trung tâm: xem, cấp lại mật khẩu, thêm và gỡ (thêm và gỡ phải nhập lại mật khẩu). */
export function OwnerManager({ tenant, onChanged }: { tenant: TenantDetail; onChanged: (tenant: TenantDetail) => void }) {
  const canSupportAccounts = usePlatformPermission(PLATFORM_USER_READ);
  const canRecover = usePlatformPermission(PLATFORM_USER_RECOVER);
  const canManage = usePlatformPermission(PLATFORM_OWNER_MANAGE) && tenant.status !== "ARCHIVED";
  const [isAdding, setIsAdding] = useState(false);
  const [removing, setRemoving] = useState<TenantOwner>();
  const [added, setAdded] = useState<PasswordLink>();
  const notify = useToast();

  return (
    <Card className="p-4">
      <h2>Chủ đang hoạt động</h2>
      {tenant.status === "PROVISIONING" ? <p className="mt-2 text-sm text-muted">Chủ chỉ đăng nhập được sau khi trung tâm chuyển sang Hoạt động.</p> : null}
      <ul className="mt-4 space-y-3">
        {tenant.owners.map((owner) => (
          <li key={owner.userId}>
            {canSupportAccounts ? <Link className="ui-link block font-semibold" href={`/platform/accounts/${owner.userId}`}>{owner.displayName}</Link> : <span className="block font-semibold">{owner.displayName}</span>}
            <span className="break-all text-xs text-muted">{owner.userId}</span>
            {owner.hasSignedIn === false ? <p className="mt-1 text-sm text-warning">Chưa đăng nhập lần nào. Tạo link đặt mật khẩu và gửi cho chủ.</p> : null}
            {canRecover ? <OwnerPasswordLink userId={owner.userId} name={owner.displayName} /> : null}
            {canManage && tenant.owners.length > 1 ? <Button className="mt-1" variant="ghost" size="sm" onClick={() => { setRemoving(owner); }}>Gỡ quyền chủ</Button> : null}
          </li>
        ))}
      </ul>
      {tenant.owners.length === 0 ? <p className="mt-3 text-sm text-muted">Chưa có chủ đang hoạt động.</p> : null}
      {added ? <OneTimeLink link={added} name="chủ mới" /> : null}
      {canManage ? <Button className="mt-3" variant="secondary" size="sm" onClick={() => { setAdded(undefined); setIsAdding(true); }}>Thêm chủ</Button> : null}
      {removing ? (
        <Dialog variant="center" title={`Gỡ quyền chủ của ${removing.displayName}`} onClose={() => setRemoving(undefined)}>
          <RemoveOwner key={removing.userId} tenantId={tenant.id} owner={removing} onCancel={() => setRemoving(undefined)} onDone={(next) => { setRemoving(undefined); notify("Đã gỡ quyền chủ."); onChanged(next); }} />
        </Dialog>
      ) : null}
      {isAdding ? (
        <Dialog title="Thêm chủ" onClose={() => setIsAdding(false)}>
          <AddOwner tenantId={tenant.id} onCancel={() => setIsAdding(false)} onDone={(next, link) => { setIsAdding(false); setAdded(link ?? undefined); notify("Đã thêm chủ."); onChanged(next); }} />
        </Dialog>
      ) : null}
    </Card>
  );
}

function AddOwner({ tenantId, onDone, onCancel }: { tenantId: string; onDone: (tenant: TenantDetail, link: PasswordLink | null) => void; onCancel: () => void }) {
  const [identifier, setIdentifier] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [confirmation, setConfirmation] = useState(EMPTY_CONFIRMATION);
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(undefined);
    setIsSubmitting(true);
    try {
      const result = await addTenantOwner(tenantId, { identifier: identifier.trim(), displayName: displayName.trim() || undefined, confirmation: toConfirmation(confirmation) });
      onDone(result.tenant, result.passwordLink);
    } catch (failure) {
      setError(failure);
      setIsSubmitting(false);
    }
  }

  return (
    <form onSubmit={submit} aria-label="Thêm chủ">
      <Alert tone="warning">Chủ xem và sửa được toàn bộ dữ liệu của trung tâm, kể cả học viên. Chỉ thêm khi trung tâm yêu cầu.</Alert>
      <label htmlFor="owner-identifier" className="mt-3 mb-1 block text-sm font-semibold">Email hoặc số điện thoại</label>
      <Input id="owner-identifier" required maxLength={254} value={identifier} onChange={(event) => setIdentifier(event.target.value)} disabled={isSubmitting} />
      <label htmlFor="owner-name" className="mt-3 mb-1 block text-sm font-semibold">Tên chủ (nếu chưa có tài khoản)</label>
      <Input id="owner-name" maxLength={200} value={displayName} onChange={(event) => setDisplayName(event.target.value)} disabled={isSubmitting} />
      <IdentityFields id="add-owner" value={confirmation} onChange={setConfirmation} disabled={isSubmitting} />
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <div className="mt-3 flex gap-2">
        <Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang thêm…" : "Xác nhận thêm chủ"}</Button>
        <Button variant="secondary" disabled={isSubmitting} onClick={onCancel}>Hủy</Button>
      </div>
    </form>
  );
}

function RemoveOwner({ tenantId, owner, onDone, onCancel }: { tenantId: string; owner: TenantOwner; onDone: (tenant: TenantDetail) => void; onCancel: () => void }) {
  const [confirmation, setConfirmation] = useState(EMPTY_CONFIRMATION);
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(undefined);
    setIsSubmitting(true);
    try {
      onDone(await removeTenantOwner(tenantId, owner.userId, toConfirmation(confirmation)));
    } catch (failure) {
      setError(failure);
      setIsSubmitting(false);
    }
  }

  return (
    <form onSubmit={submit} aria-label={`Gỡ quyền chủ của ${owner.displayName}`}>
      <Alert tone="warning">{owner.displayName} không còn quyền chủ. Vai trò khác trong trung tâm (nếu có) giữ nguyên.</Alert>
      <IdentityFields id="remove-owner" value={confirmation} onChange={setConfirmation} disabled={isSubmitting} />
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <div className="mt-3 flex gap-2">
        <Button type="submit" variant="danger" disabled={isSubmitting}>{isSubmitting ? "Đang gỡ…" : "Xác nhận gỡ"}</Button>
        <Button variant="secondary" disabled={isSubmitting} onClick={onCancel}>Hủy</Button>
      </div>
    </form>
  );
}
