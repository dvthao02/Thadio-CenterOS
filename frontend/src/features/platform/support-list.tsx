"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge, type BadgeTone } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { Pager } from "@/components/ui/pager";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { createSupportCase, listSupportCases } from "@/services/support-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_SUPPORT_MANAGE, PLATFORM_SUPPORT_READ } from "@/types/auth";
import type { SupportCase, SupportStatus } from "@/types/support";

import { CenterPicker, type Center } from "./center-picker";
import { usePlatformPermission } from "./platform-access";
import { SupportDetail } from "./support-detail";

export const SUPPORT_STATUS: Record<SupportStatus, { label: string; tone: BadgeTone }> = {
  OPEN: { label: "Mới", tone: "warning" },
  IN_PROGRESS: { label: "Đang xử lý", tone: "info" },
  DONE: { label: "Xong", tone: "success" },
};

export const SUPPORT_PRIVACY_HINT = "Không ghi tên, số điện thoại hay thông tin của học viên và phụ huynh vào đây.";

export function SupportList() {
  const canManage = usePlatformPermission(PLATFORM_SUPPORT_READ);
  const canWrite = usePlatformPermission(PLATFORM_SUPPORT_MANAGE);
  const [status, setStatus] = useState<SupportStatus | "">("");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<SupportCase>>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const [isCreating, setIsCreating] = useState(false);
  const [viewing, setViewing] = useState<SupportCase>();

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try {
      setResult(await listSupportCases({ status, page, size: 20 }));
    } catch (failure) {
      setError(failure);
    } finally {
      setIsLoading(false);
    }
  }, [status, page]);

  useEffect(() => {
    if (!canManage) return;
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canManage, load]);

  if (!canManage) return <Alert>Tài khoản không có quyền xem sổ hỗ trợ.</Alert>;

  return (
    <div>
      <PageHeader
        title="Hỗ trợ"
        meta={result ? `${result.totalItems} yêu cầu` : undefined}
        actions={canWrite && <Button size="sm" icon="plus" onClick={() => setIsCreating(true)}>Ghi yêu cầu mới</Button>}
      />

      {isCreating ? (
        <Dialog title="Ghi yêu cầu hỗ trợ" onClose={() => setIsCreating(false)}>
          <NewSupportCase />
        </Dialog>
      ) : null}
      {viewing ? (
        <Dialog size="wide" title={viewing.title} fullHref={`/platform/support/${viewing.id}`} onClose={() => { setViewing(undefined); void load(); }}>
          <SupportDetail id={viewing.id} />
        </Dialog>
      ) : null}

      <Card className="mt-3 p-3">
        <label htmlFor="support-filter" className="block text-sm font-semibold">Trạng thái</label>
        <select id="support-filter" className="mt-1 w-full md:w-72" value={status} onChange={(event) => { setStatus(event.target.value as SupportStatus | ""); setPage(0); }}>
          <option value="">Tất cả (việc chưa xong lên trước)</option>
          {Object.entries(SUPPORT_STATUS).map(([value, item]) => <option key={value} value={value}>{item.label}</option>)}
        </select>
        <p className="mt-1 text-xs text-muted">Sổ nội bộ của ClassOS, trung tâm không nhìn thấy.</p>
      </Card>

      <div className="mt-5" aria-live="polite">
        {isLoading && !result ? <Spinner label="Đang tải sổ hỗ trợ" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && result?.items.length === 0 ? <Alert>Chưa có yêu cầu nào.</Alert> : null}
      </div>

      {!error && result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3">
            <table className="ui-table">
              <thead><tr><th>Yêu cầu</th><th>Trung tâm</th><th>Trạng thái</th><th>Cập nhật</th></tr></thead>
              <tbody>
                {result.items.map((item) => (
                  <tr key={item.id} className="ui-row-open" onClick={rowOpen(() => setViewing(item))}>
                    <td><DrawerLink className="ui-link font-semibold" href={`/platform/support/${item.id}`} onOpen={() => setViewing(item)}>{item.title}</DrawerLink></td>
                    <td><Link className="ui-link" href={`/platform/tenants/${item.tenantId}`}>{item.tenantName}</Link></td>
                    <td><Badge tone={SUPPORT_STATUS[item.status].tone}>{SUPPORT_STATUS[item.status].label}</Badge></td>
                    <td>{formatDateTime(item.updatedAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager page={page} size={result.size} total={result.totalItems} unit="yêu cầu" onPage={setPage} />
        </>
      ) : null}
    </div>
  );
}

export function NewSupportCase({ center: fixedCenter }: { center?: Center }) {
  const router = useRouter();
  const [center, setCenter] = useState<Center | undefined>(fixedCenter);
  const [title, setTitle] = useState("");
  const [note, setNote] = useState("");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!center || !title.trim()) return;
    setError(undefined);
    setIsSubmitting(true);
    try {
      const created = await createSupportCase({ tenantId: center.id, title: title.trim(), note: note.trim() || undefined });
      router.push(`/platform/support/${created.item.id}`);
    } catch (failure) {
      setError(failure);
      setIsSubmitting(false);
    }
  }

  if (!center) return <CenterPicker onPick={setCenter} />;

  return (
    <Card className="p-4">
      <form onSubmit={submit}>
        <h2 className="font-semibold">{center.name}</h2>
        {fixedCenter ? null : <Button variant="ghost" size="sm" icon="refresh" onClick={() => setCenter(undefined)}>Chọn trung tâm khác</Button>}
        <label htmlFor="support-title" className="mt-3 mb-1 block text-sm font-semibold">Yêu cầu</label>
        <Input id="support-title" required maxLength={200} value={title} onChange={(event) => setTitle(event.target.value)} disabled={isSubmitting} />
        <label htmlFor="support-note" className="mt-3 mb-1 block text-sm font-semibold">Ghi chú thêm (không bắt buộc)</label>
        <textarea id="support-note" className="w-full" maxLength={2000} value={note} onChange={(event) => setNote(event.target.value)} disabled={isSubmitting} />
        <p className="mt-1 text-xs text-muted">{SUPPORT_PRIVACY_HINT}</p>
        {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
        <div className="mt-3"><Button type="submit" icon="save" disabled={isSubmitting || !title.trim()}>{isSubmitting ? "Đang lưu…" : "Lưu yêu cầu"}</Button></div>
      </form>
    </Card>
  );
}
