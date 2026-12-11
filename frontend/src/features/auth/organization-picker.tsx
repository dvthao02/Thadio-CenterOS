"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Card } from "@/components/ui/card";
import { Spinner } from "@/components/ui/spinner";
import { selectOrganization } from "@/lib/selected-organization";
import { isStaffMembership, listMemberships } from "@/services/auth-service";
import type { Membership } from "@/types/auth";

import { membershipRoleLabel } from "@/features/management/staff/staff-presenter";

export function OrganizationPicker() {
  const router = useRouter();
  const [memberships, setMemberships] = useState<Membership[]>([]);
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    listMemberships()
      .then((all) => setMemberships(all.filter(isStaffMembership)))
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
          className="rounded-card text-left focus-visible:outline-none"
          onClick={() => {
            selectOrganization(membership.tenantId);
            router.push("/manage");
          }}
        >
          <Card className="p-4 transition hover:border-primary hover:shadow-md">
            <p className="text-lg font-semibold">{membership.tenantName ?? membership.slug}</p>
            {membership.tenantName ? <p className="text-xs text-muted">{membership.slug}</p> : null}
            <p className="mt-1 text-sm text-muted">Vai trò: {membershipRoleLabel(membership)}</p>
          </Card>
        </button>
      ))}
      {memberships.length === 0 ? <p className="text-muted">Tài khoản chưa thuộc tổ chức đang hoạt động nào.</p> : null}
    </div>
  );
}
