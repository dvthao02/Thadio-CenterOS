"use client";

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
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
        <p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Learning Portal</p>
        <h1 className="mt-2 text-2xl font-black">Chọn tổ chức</h1>
        <p className="mt-2 text-sm text-slate-600">Chỉ các tổ chức mà bạn có vai trò người giám hộ được hiển thị.</p>
        <div className="mt-5 grid gap-3">
          {memberships.map((membership) => (
            <button
              key={membership.tenantId}
              type="button"
              className="rounded-2xl text-left focus-visible:outline-none"
              onClick={() => {
                selectOrganization(membership.tenantId);
                setIsLoadingChildren(true);
                setTenantId(membership.tenantId);
              }}
            >
              <Card className="p-5 transition hover:border-cyan-400">
                <p className="font-bold">{membership.slug}</p>
                <p className="mt-1 text-sm text-slate-600">Xem thông tin các con được liên kết</p>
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
          <p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Learning Portal</p>
          <h1 className="mt-1 text-2xl font-black tracking-tight">Con của tôi</h1>
        </div>
        {memberships.length > 1 ? (
          <Button variant="ghost" className="shrink-0" onClick={() => { clearSelectedOrganization(); setTenantId(null); setChildren([]); setSelectedStudentId(null); }}>Đổi tổ chức</Button>
        ) : null}
      </div>

      {isLoadingChildren ? <div className="mt-6"><Spinner label="Đang tải danh sách học viên" /></div> : null}
      {error ? <div className="mt-5"><ErrorNotice error={error} /></div> : null}
      {!isLoadingChildren && !error && children.length === 0 ? <Alert className="mt-5">Chưa có học viên đang hoạt động được liên kết với tài khoản này.</Alert> : null}

      {!isLoadingChildren && !error ? (
        <div className="mt-5 grid gap-3 sm:grid-cols-2">
          {children.map((child) => (
            <button key={child.studentId} type="button" aria-pressed={child.studentId === selectedStudentId} className="rounded-2xl text-left focus-visible:outline-none" onClick={() => setSelectedStudentId(child.studentId)}>
              <Card className={`p-4 transition ${child.studentId === selectedStudentId ? "border-cyan-700 ring-2 ring-cyan-100" : "hover:border-cyan-400"}`}>
                <div className="flex items-start justify-between gap-3">
                  <p className="font-bold">{child.fullName}</p>
                  {child.isPrimary ? <span className="rounded-full bg-cyan-50 px-2 py-1 text-xs font-bold text-cyan-800">Liên hệ chính</span> : null}
                </div>
                <p className="mt-1 text-sm text-slate-600">{child.birthDate ? `Ngày sinh ${formatDate(child.birthDate)}` : "Chưa có ngày sinh"}</p>
                <p className="mt-2 text-xs text-slate-500">{child.classes.length} lớp đang liên kết</p>
              </Card>
            </button>
          ))}
        </div>
      ) : null}

      {selectedChild ? <LearningChildPanels key={`${tenantId}-${selectedChild.studentId}`} tenantId={tenantId} child={selectedChild} /> : children.length > 0 ? <Alert className="mt-5">Chọn một học viên để xem lịch học, chuyên cần, hóa đơn và thanh toán.</Alert> : null}
    </div>
  );
}
