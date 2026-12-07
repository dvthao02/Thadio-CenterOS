"use client";

import { useRouter } from "next/navigation";
import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { useCurrentUser } from "@/hooks/use-current-user";
import { createTenant } from "@/services/tenant-service";
import { PLATFORM_TENANT_MANAGE, hasPlatformPermission } from "@/types/auth";

import { PermissionNote } from "./permission-note";

export function CreateTenantForm() {
  const router = useRouter();
  const { user, isLoading: isUserLoading } = useCurrentUser();
  const [name, setName] = useState("");
  const [slug, setSlug] = useState("");
  const [ownerIdentifier, setOwnerIdentifier] = useState("");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const canManage = user ? hasPlatformPermission(user, PLATFORM_TENANT_MANAGE) : false;

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsSubmitting(true);
    setError(undefined);
    try {
      const tenant = await createTenant({ name: name.trim(), slug: slug.trim(), ownerIdentifier: ownerIdentifier.trim() });
      router.replace(`/platform/tenants/${tenant.id}`);
    } catch (reason) {
      setError(reason);
      setIsSubmitting(false);
    }
  }

  if (!isUserLoading && !canManage) return <PermissionNote />;

  return (
    <Card className="mt-7 max-w-2xl p-5 sm:p-7">
      <form className="space-y-5" onSubmit={handleSubmit}>
        <div><label htmlFor="name" className="mb-2 block text-sm font-semibold">Tên tổ chức</label><Input id="name" maxLength={100} required value={name} onChange={(e) => setName(e.target.value)} disabled={isSubmitting} /></div>
        <div><label htmlFor="slug" className="mb-2 block text-sm font-semibold">Đường dẫn</label><Input id="slug" maxLength={63} pattern="[a-z0-9]+(?:-[a-z0-9]+)*" required value={slug} onChange={(e) => setSlug(e.target.value.toLowerCase())} disabled={isSubmitting} /><p className="mt-1 text-xs text-slate-500">Chữ thường, số và dấu gạch ngang; ví dụ: lop-minh-anh.</p></div>
        <div><label htmlFor="ownerIdentifier" className="mb-2 block text-sm font-semibold">Email hoặc số điện thoại của chủ</label><Input id="ownerIdentifier" maxLength={254} required value={ownerIdentifier} onChange={(e) => setOwnerIdentifier(e.target.value)} disabled={isSubmitting} /><p className="mt-1 text-xs text-slate-500">Tài khoản chủ phải tồn tại và đang hoạt động.</p></div>
        {error ? <ErrorNotice error={error} /> : null}
        <div className="flex flex-wrap gap-3"><Button type="submit" disabled={isSubmitting || !canManage}>{isSubmitting ? "Đang tạo…" : "Tạo tổ chức"}</Button><Button variant="secondary" onClick={() => router.back()} disabled={isSubmitting}>Hủy</Button></div>
      </form>
    </Card>
  );
}
