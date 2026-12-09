"use client";

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { clearSelectedOrganization, getSelectedTenantId, selectOrganization } from "@/lib/selected-organization";
import { formatDate } from "@/lib/utils";
import { listMemberships } from "@/services/auth-service";
import { listLearningChildren } from "@/services/learning-service";
import type { Membership } from "@/types/auth";
import type { LearningChild } from "@/types/learning";

import { LearningChildPanels } from "./learning-child-panels";

export function LearningPortal() {
  const [memberships, setMemberships] = useState<Membership[]>([]);
  const [tenantId, setTenantId] = useState<string | null>(null);
  const [children, setChildren] = useState<LearningChild[]>([]);
  const [selectedStudentId, setSelectedStudentId] = useState<string | null>(null);
  const [error, setError] = useState<unknown>();
  const [isLoadingMemberships, setIsLoadingMemberships] = useState(true);
  const [isLoadingChildren, setIsLoadingChildren] = useState(false);

  useEffect(() => {
    let isMounted = true;
    listMemberships()
      .then((all) => {
        if (!isMounted) return;
        const guardianMemberships = all.filter((membership) => membership.roles.includes("GUARDIAN"));
        const storedTenantId = getSelectedTenantId();
        const selected = guardianMemberships.find((membership) => membership.tenantId === storedTenantId);
        setMemberships(guardianMemberships);
        if (selected) {
          setIsLoadingChildren(true);
          setTenantId(selected.tenantId);
        } else if (guardianMemberships.length === 1) {
          selectOrganization(guardianMemberships[0].tenantId);
          setIsLoadingChildren(true);
          setTenantId(guardianMemberships[0].tenantId);
        } else {
          clearSelectedOrganization();
        }
      })
      .catch((reason: unknown) => {
        if (isMounted) setError(reason);
      })
      .finally(() => {
        if (isMounted) setIsLoadingMemberships(false);
      });
    return () => { isMounted = false; };
  }, []);

  useEffect(() => {
    if (!tenantId) return;
    let isMounted = true;
    const timer = setTimeout(() => {
      setIsLoadingChildren(true);
      setError(undefined);
      listLearningChildren(tenantId)
        .then((response) => {
          if (!isMounted) return;
          setChildren(response.items);
          setSelectedStudentId((current) => current && response.items.some((child) => child.studentId === current) ? current : null);
        })
        .catch((reason: unknown) => {
          if (isMounted) setError(reason);
        })
        .finally(() => {
          if (isMounted) setIsLoadingChildren(false);
        });
    }, 0);
    return () => { isMounted = false; clearTimeout(timer); };
  }, [tenantId]);

  if (isLoadingMemberships) return <Spinner label="Đang tải tổ chức" />;
  if (error && !tenantId) return <ErrorNotice error={error} />;

  if (!tenantId) {
    return (
      <div>
        <p className="text-sm font-semibold uppercase tracking-widest text-primary">Learning Portal</p>
        <h1 className="mt-2 text-2xl font-semibold">Chọn tổ chức</h1>
        <p className="mt-2 text-sm text-muted">Chỉ các tổ chức mà bạn có vai trò người giám hộ được hiển thị.</p>
        <div className="mt-5 grid gap-3">
          {memberships.map((membership) => (
            <button
              key={membership.tenantId}
              type="button"
              className="rounded-card text-left focus-visible:outline-none"
              onClick={() => {
                selectOrganization(membership.tenantId);
                setIsLoadingChildren(true);
                setTenantId(membership.tenantId);
              }}
            >
              <Card className="p-4 transition hover:border-primary">
                <p className="font-semibold">{membership.slug}</p>
                <p className="mt-1 text-sm text-muted">Xem thông tin các con được liên kết</p>
              </Card>
            </button>
          ))}
          {memberships.length === 0 ? <Alert>Tài khoản chưa có liên kết người giám hộ tại tổ chức đang hoạt động.</Alert> : null}
        </div>
      </div>
    );
  }

  const selectedChild = children.find((child) => child.studentId === selectedStudentId);
  return (
    <div>
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-sm font-semibold uppercase tracking-widest text-primary">Learning Portal</p>
          <h1 className="mt-1 text-2xl font-semibold tracking-tight">Con của tôi</h1>
        </div>
        {memberships.length > 1 ? (
          <IconButton icon="building" label="Đổi tổ chức" onClick={() => { clearSelectedOrganization(); setTenantId(null); setChildren([]); setSelectedStudentId(null); }} />
        ) : null}
      </div>

      {isLoadingChildren ? <div className="mt-6"><Spinner label="Đang tải danh sách học viên" /></div> : null}
      {error ? <div className="mt-5"><ErrorNotice error={error} /></div> : null}
      {!isLoadingChildren && !error && children.length === 0 ? <Alert className="mt-5">Chưa có học viên đang hoạt động được liên kết với tài khoản này.</Alert> : null}

      {!isLoadingChildren && !error ? (
        <div className="mt-5 grid gap-3 sm:grid-cols-2">
          {children.map((child) => (
            <button key={child.studentId} type="button" className="rounded-card text-left focus-visible:outline-none" onClick={() => setSelectedStudentId(child.studentId)}>
              <Card className="p-4 transition hover:border-primary">
                <div className="flex items-start justify-between gap-3">
                  <p className="font-semibold">{child.fullName}</p>
                  {child.isPrimary ? <Badge tone="info">Liên hệ chính</Badge> : null}
                </div>
                <p className="mt-1 text-sm text-muted">{child.birthDate ? `Ngày sinh ${formatDate(child.birthDate)}` : "Chưa có ngày sinh"}</p>
                <p className="mt-2 text-xs text-muted">{child.classes.length} lớp đang liên kết</p>
              </Card>
            </button>
          ))}
        </div>
      ) : null}

      {selectedChild ? (
        <Dialog size="wide" title={selectedChild.fullName} onClose={() => setSelectedStudentId(null)}>
          <LearningChildPanels key={`${tenantId}-${selectedChild.studentId}`} tenantId={tenantId} child={selectedChild} />
        </Dialog>
      ) : children.length > 0 ? <p className="mt-4 text-sm text-muted">Chọn một học viên để xem lịch học, chuyên cần, hóa đơn và thanh toán.</p> : null}
    </div>
  );
}
