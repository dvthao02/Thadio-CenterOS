"use client";

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { DrawerLink } from "@/components/ui/layers";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { listSupportCases } from "@/services/support-service";
import { PLATFORM_SUPPORT_MANAGE } from "@/types/auth";
import type { SupportCase } from "@/types/support";

import { usePlatformPermission } from "./platform-access";
import { SupportDetail } from "./support-detail";
import { NewSupportCase, SUPPORT_STATUS } from "./support-list";

/** Yêu cầu hỗ trợ của một trung tâm, đọc từ cùng sổ hỗ trợ. */
export function TenantSupportCases({ tenantId, tenantName }: { tenantId: string; tenantName: string }) {
  const [cases, setCases] = useState<SupportCase[]>();
  const [error, setError] = useState<unknown>();
  const [isCreating, setIsCreating] = useState(false);
  const [viewing, setViewing] = useState<SupportCase>();
  const canWrite = usePlatformPermission(PLATFORM_SUPPORT_MANAGE);

  useEffect(() => {
    let isCurrent = true;
    listSupportCases({ tenantId, page: 0, size: 20 })
      .then((page) => { if (isCurrent) setCases(page.items); })
      .catch((failure: unknown) => { if (isCurrent) setError(failure); });
    return () => { isCurrent = false; };
  }, [tenantId]);

  return (
    <Card className="p-4">
      <div className="flex items-center justify-between gap-3">
        <h2>Yêu cầu hỗ trợ</h2>
        {canWrite ? <Button size="sm" variant="secondary" icon="plus" onClick={() => setIsCreating(true)}>Ghi yêu cầu mới</Button> : null}
      </div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {!cases && !error ? <Spinner label="Đang tải yêu cầu hỗ trợ" /> : null}
      {cases?.length === 0 ? <p className="mt-3 text-sm text-muted">Chưa có yêu cầu nào.</p> : null}
      <ul className="mt-3 space-y-2">
        {cases?.map((item) => (
          <li key={item.id} className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-2">
            <DrawerLink className="ui-link" href={`/platform/support/${item.id}`} onOpen={() => setViewing(item)}>{item.title}</DrawerLink>
            <span className="flex items-center gap-2 text-xs text-muted"><Badge tone={SUPPORT_STATUS[item.status].tone}>{SUPPORT_STATUS[item.status].label}</Badge>{formatDateTime(item.updatedAt)}</span>
          </li>
        ))}
      </ul>
      {viewing ? (
        <Dialog size="wide" title={viewing.title} fullHref={`/platform/support/${viewing.id}`} onClose={() => setViewing(undefined)}>
          <SupportDetail id={viewing.id} />
        </Dialog>
      ) : null}
      {isCreating ? (
        <Dialog title="Ghi yêu cầu hỗ trợ" onClose={() => setIsCreating(false)}>
          <NewSupportCase center={{ id: tenantId, name: tenantName }} />
        </Dialog>
      ) : null}
    </Card>
  );
}
