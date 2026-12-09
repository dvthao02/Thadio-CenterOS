"use client";

import Link from "next/link";
import { type FormEvent, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { addSupportNote, changeSupportStatus, getSupportCase } from "@/services/support-service";
import { PLATFORM_SUPPORT_MANAGE, PLATFORM_SUPPORT_READ } from "@/types/auth";
import type { SupportCaseDetail, SupportStatus } from "@/types/support";

import { usePlatformPermission } from "./platform-access";
import { SUPPORT_PRIVACY_HINT, SUPPORT_STATUS } from "./support-list";

export function SupportDetail({ id }: { id: string }) {
  const canManage = usePlatformPermission(PLATFORM_SUPPORT_READ);
  const canWrite = usePlatformPermission(PLATFORM_SUPPORT_MANAGE);
  const [detail, setDetail] = useState<SupportCaseDetail>();
  const [note, setNote] = useState("");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    if (!canManage) return;
    getSupportCase(id).then(setDetail).catch(setError);
  }, [canManage, id]);

  async function run(action: () => Promise<SupportCaseDetail>) {
    setError(undefined);
    setIsSubmitting(true);
    try {
      setDetail(await action());
      return true;
    } catch (failure) {
      setError(failure);
      return false;
    } finally {
      setIsSubmitting(false);
    }
  }

  async function submitNote(event: FormEvent) {
    event.preventDefault();
    if (!note.trim()) return;
    if (await run(() => addSupportNote(id, note.trim()))) setNote("");
  }

  if (!canManage) return <Alert>Tài khoản không có quyền xem sổ hỗ trợ.</Alert>;

  const back = { href: "/platform/support", label: "Hỗ trợ" };
  if (!detail) {
    return <div><PageHeader title="Yêu cầu hỗ trợ" back={back} />{error ? <ErrorNotice error={error} /> : <Spinner label="Đang tải yêu cầu" />}</div>;
  }

  const { item, notes } = detail;
  return (
    <div>
      <PageHeader title={item.title} back={back} />
      <Card className="p-4">
        <p>
          <Badge tone={SUPPORT_STATUS[item.status].tone}>{SUPPORT_STATUS[item.status].label}</Badge>{" "}
          <Link className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}`}>{item.tenantName}</Link>
        </p>
        <p className="mt-1 text-sm text-muted">Ghi bởi {item.createdByName ?? "tài khoản không còn"} lúc {formatDateTime(item.createdAt)}</p>
        <div className="mt-3 flex flex-wrap gap-3">
          {(Object.keys(SUPPORT_STATUS) as SupportStatus[]).filter((status) => canWrite && status !== item.status).map((status) => (
            <Button key={status} variant="secondary" size="sm" icon="right" disabled={isSubmitting} onClick={() => void run(() => changeSupportStatus(id, status, item.version))}>
              Chuyển sang {SUPPORT_STATUS[status].label}
            </Button>
          ))}
        </div>
      </Card>

      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}

      <Card className="mt-3 p-4">
        <h2>Ghi chú</h2>
        {notes.length === 0 ? <Alert className="mt-2">Chưa có ghi chú.</Alert> : (
          <ul className="mt-2 flex flex-col gap-3">
            {notes.map((entry) => (
              <li key={entry.id} className="border-t border-line pt-3">
                <p className="whitespace-pre-wrap">{entry.body}</p>
                <p className="mt-1 text-xs text-muted">{entry.createdByName ?? "Tài khoản không còn"} · {formatDateTime(entry.createdAt)}</p>
              </li>
            ))}
          </ul>
        )}
        {canWrite ? <form className="mt-4" onSubmit={submitNote}>
          <label htmlFor="support-new-note" className="mb-1 block text-sm font-semibold">Thêm ghi chú</label>
          <textarea id="support-new-note" className="w-full" maxLength={2000} value={note} onChange={(event) => setNote(event.target.value)} disabled={isSubmitting} />
          <p className="mt-1 text-xs text-muted">{SUPPORT_PRIVACY_HINT} Ghi chú đã lưu không sửa hay xóa được.</p>
          <div className="mt-2"><Button type="submit" icon="save" disabled={isSubmitting || !note.trim()}>Lưu ghi chú</Button></div>
        </form> : null}
      </Card>
    </div>
  );
}
