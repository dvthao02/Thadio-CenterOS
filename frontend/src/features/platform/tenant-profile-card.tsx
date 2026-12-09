"use client";

import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { formatDateTime } from "@/lib/utils";
import { updateTenant } from "@/services/tenant-service";
import type { TenantDetail } from "@/types/tenant";

const FIELDS = [
  { key: "name", label: "Tên trung tâm", type: "text", maxLength: 100, required: true },
  { key: "contactName", label: "Người liên hệ", type: "text", maxLength: 100, required: false },
  { key: "contactPhone", label: "Điện thoại liên hệ", type: "tel", maxLength: 30, required: false },
  { key: "contactEmail", label: "Email liên hệ", type: "email", maxLength: 254, required: false },
] as const;

type Draft = Record<(typeof FIELDS)[number]["key"], string>;

function draftOf(tenant: TenantDetail): Draft {
  return {
    name: tenant.name,
    contactName: tenant.contactName ?? "",
    contactPhone: tenant.contactPhone ?? "",
    contactEmail: tenant.contactEmail ?? "",
  };
}

export function TenantProfileCard({ tenant, canEdit, onSaved }: { tenant: TenantDetail; canEdit: boolean; onSaved: (tenant: TenantDetail) => void }) {
  const [draft, setDraft] = useState<Draft>();
  const [error, setError] = useState<unknown>();
  const [isSaving, setIsSaving] = useState(false);

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!draft) return;
    setIsSaving(true);
    setError(undefined);
    try {
      onSaved(await updateTenant(tenant.id, { ...draft, version: tenant.version }));
      setDraft(undefined);
    } catch (reason) {
      setError(reason);
    } finally {
      setIsSaving(false);
    }
  }

  return (
    <Card className="p-4">
      <div className="flex items-center justify-between gap-3">
        <h2>Thông tin</h2>
        {canEdit ? <IconButton icon="edit" label="Sửa" onClick={() => { setError(undefined); setDraft(draftOf(tenant)); }} /> : null}
      </div>
      {draft ? (
        <Dialog title="Sửa thông tin trung tâm" onClose={() => { if (!isSaving) setDraft(undefined); }}>
        <form className="space-y-3" onSubmit={save}>
          {FIELDS.map((field) => (
            <div key={field.key}>
              <label htmlFor={`tenant-${field.key}`} className="mb-1 block text-sm font-semibold">{field.label}</label>
              <Input id={`tenant-${field.key}`} type={field.type} maxLength={field.maxLength} required={field.required} disabled={isSaving} value={draft[field.key]} onChange={(event) => setDraft({ ...draft, [field.key]: event.target.value })} />
            </div>
          ))}
          {error ? <ErrorNotice error={error} /> : null}
          <div className="flex gap-2">
            <Button type="submit" icon="save" disabled={isSaving}>{isSaving ? "Đang lưu…" : "Lưu"}</Button>
            <Button variant="secondary" disabled={isSaving} onClick={() => setDraft(undefined)}>Hủy</Button>
          </div>
        </form>
        </Dialog>
      ) : null}
        <dl className="mt-4 grid gap-3 text-sm">
          <div><dt className="text-muted">Người liên hệ</dt><dd className="mt-1">{tenant.contactName ?? "Chưa có"}</dd></div>
          <div><dt className="text-muted">Điện thoại liên hệ</dt><dd className="mt-1">{tenant.contactPhone ?? "Chưa có"}</dd></div>
          <div><dt className="text-muted">Email liên hệ</dt><dd className="mt-1 break-all">{tenant.contactEmail ?? "Chưa có"}</dd></div>
          <div><dt className="text-muted">Mã trung tâm</dt><dd className="mt-1 break-all font-mono">{tenant.id}</dd></div>
          <div><dt className="text-muted">Ngày tạo</dt><dd className="mt-1">{formatDateTime(tenant.createdAt)}</dd></div>
          <div><dt className="text-muted">Cập nhật</dt><dd className="mt-1">{formatDateTime(tenant.updatedAt)}</dd></div>
        </dl>
    </Card>
  );
}
