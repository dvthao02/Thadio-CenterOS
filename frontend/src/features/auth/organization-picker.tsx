"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Card } from "@/components/ui/card";
import { Spinner } from "@/components/ui/spinner";
import { selectOrganization } from "@/lib/selected-organization";
import { listMemberships } from "@/services/auth-service";
import type { Membership } from "@/types/auth";

export function OrganizationPicker() {
  const router = useRouter();
  const [memberships, setMemberships] = useState<Membership[]>([]);
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    listMemberships()
      .then((all) => setMemberships(all.filter((membership) => membership.roles.some((role) => role !== "GUARDIAN"))))
      .catch(setError)
      .finally(() => setIsLoading(false));
  }, []);

  if (isLoading) return <Spinner label="Đang tải tổ chức" />;
  if (error) return <ErrorNotice error={error} />;

  return (
    <div className="grid gap-3">
      {memberships.map((membership) => (
        <button
          key={membership.tenantId}
          type="button"
          className="rounded-2xl text-left focus-visible:outline-none"
          onClick={() => {
            selectOrganization(membership.tenantId);
            router.push("/manage");
          }}
        >
          <Card className="p-5 transition hover:border-cyan-400 hover:shadow-md">
            <p className="text-lg font-bold">{membership.slug}</p>
            <p className="mt-1 text-sm text-slate-600">Vai trò: {membership.roles.join(", ")}</p>
          </Card>
        </button>
      ))}
      {memberships.length === 0 ? <p className="text-slate-600">Tài khoản chưa thuộc tổ chức đang hoạt động nào.</p> : null}
    </div>
  );
}
