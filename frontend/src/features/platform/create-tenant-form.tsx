"use client";

import { useRouter } from "next/navigation";
import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api-error";
import { createTenant } from "@/services/tenant-service";
import { PLATFORM_TENANT_MANAGE } from "@/types/auth";

import { useExistingAccount } from "./existing-account";
import { usePlatformPermission } from "./platform-access";

// Lỗi 404 ở đây mang hướng dẫn cụ thể của máy chủ (cần nhập tên chủ), không dùng câu chung.
function CreateError({ error }: { error: unknown }) {
  if (error instanceof ApiError && error.code === "RESOURCE_NOT_FOUND" && error.problem?.detail) {
    return <Alert tone="danger">{error.problem.detail}</Alert>;
  }
  return <ErrorNotice error={error} />;
}

/** Dùng ở trang riêng, hoặc trong một lớp trên danh sách (khi đó có `onCreated` và `onCancel`). */
export function CreateTenantForm({ onCreated, onCancel }: { onCreated?: (tenant: { id: string; name: string }) => void; onCancel?: () => void } = {}) {
  const router = useRouter();
  const [name, setName] = useState("");
  const [slug, setSlug] = useState("");
  const [ownerIdentifier, setOwnerIdentifier] = useState("");
  const [ownerDisplayName, setOwnerDisplayName] = useState("");
  const existing = useExistingAccount(ownerIdentifier);
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const canManage = usePlatformPermission(PLATFORM_TENANT_MANAGE);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsSubmitting(true);
    setError(undefined);
    try {
      const tenant = await createTenant({
        name: name.trim(),
        slug: slug.trim(),
        ownerIdentifier: ownerIdentifier.trim(),
        ...(ownerDisplayName.trim() ? { ownerDisplayName: ownerDisplayName.trim() } : {}),
        ...existing.request,
      });
      if (onCreated) onCreated(tenant);
      else router.replace(`/platform/tenants/${tenant.id}`);
    } catch (reason) {
      existing.note(reason);
      setError(reason);
      setIsSubmitting(false);
    }
  }

  if (!canManage) return <Alert>Tài khoản không có quyền tạo trung tâm.</Alert>;

  return (
    <Card className={onCreated ? "p-4" : "max-w-2xl p-4"}>
      <form className="space-y-5" onSubmit={handleSubmit}>
        <div><label htmlFor="name" className="mb-2 block text-sm font-semibold">Tên trung tâm</label><Input id="name" maxLength={100} required value={name} onChange={(e) => setName(e.target.value)} disabled={isSubmitting} /></div>
        <div><label htmlFor="slug" className="mb-2 block text-sm font-semibold">Đường dẫn</label><Input id="slug" maxLength={63} pattern="[a-z0-9]+(?:-[a-z0-9]+)*" required value={slug} onChange={(e) => setSlug(e.target.value.toLowerCase())} disabled={isSubmitting} /><p className="mt-1 text-xs text-muted">Chữ thường, số và dấu gạch ngang; ví dụ: lop-minh-anh.</p></div>
        <div><label htmlFor="ownerIdentifier" className="mb-2 block text-sm font-semibold">Email hoặc số điện thoại của chủ</label><Input id="ownerIdentifier" maxLength={254} required value={ownerIdentifier} onChange={(e) => setOwnerIdentifier(e.target.value)} disabled={isSubmitting} /></div>
        <div><label htmlFor="ownerDisplayName" className="mb-2 block text-sm font-semibold">Tên chủ</label><Input id="ownerDisplayName" maxLength={100} value={ownerDisplayName} onChange={(e) => setOwnerDisplayName(e.target.value)} disabled={isSubmitting} /><p className="mt-1 text-xs text-muted">Cần khi chủ chưa có tài khoản: hệ thống tạo mới, sau đó bạn tạo link đặt mật khẩu ở trang chi tiết. Nếu số hoặc email đã có tài khoản, hệ thống hỏi lại trước khi gắn.</p></div>
        {existing.field}
        {error ? <CreateError error={error} /> : null}
        <div className="flex flex-wrap gap-3"><Button type="submit" icon="done" disabled={isSubmitting}>{isSubmitting ? "Đang tạo…" : "Tạo trung tâm"}</Button><Button variant="secondary" onClick={() => (onCancel ? onCancel() : router.back())} disabled={isSubmitting}>Hủy</Button></div>
      </form>
    </Card>
  );
}
