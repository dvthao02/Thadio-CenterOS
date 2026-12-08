"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge, type BadgeTone } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { formatDate, toLocalDateInput } from "@/lib/utils";
import { listAnnouncements, publishAnnouncement, stopAnnouncement } from "@/services/announcement-service";
import { getTenant } from "@/services/tenant-service";
import type { PageResponse } from "@/types/api";
import type { Announcement, AnnouncementAudience, AnnouncementLevel } from "@/types/announcement";
import { PLATFORM_ANNOUNCEMENT_MANAGE, PLATFORM_SUPPORT_READ } from "@/types/auth";

import { CenterPicker, type Center } from "./center-picker";
import { usePlatformPermission } from "./platform-access";

const AUDIENCES: Record<AnnouncementAudience, string> = { STAFF: "Mọi nhân sự", MANAGERS: "Chủ và quản lý" };
const LEVELS: Record<AnnouncementLevel, string> = { INFO: "Thông tin", WARNING: "Cảnh báo" };
const STATES: Record<Announcement["state"], { label: string; tone: BadgeTone }> = {
  ACTIVE: { label: "Đang hiện", tone: "success" },
  SCHEDULED: { label: "Chờ đến ngày", tone: "info" },
  ENDED: { label: "Đã hết hạn", tone: "neutral" },
  STOPPED: { label: "Đã gỡ", tone: "neutral" },
};

const TEMPLATES = [
  { name: "Bảo trì", audience: "STAFF" as const, title: "Bảo trì hệ thống", body: "ClassOS tạm dừng từ …h đến …h ngày … để bảo trì. Vui lòng lưu công việc trước giờ đó." },
  { name: "Nhắc hạn gói", audience: "MANAGERS" as const, title: "Gói dịch vụ sắp hết hạn", body: "Gói của trung tâm sắp hết hạn. Vui lòng liên hệ ClassOS để gia hạn và không bị giới hạn số học viên." },
];

/** Thông báo hiện trong Management Portal của trung tâm. Không gửi email hay tin nhắn. */
export function Announcements({ tenantId }: { tenantId?: string }) {
  const canManage = usePlatformPermission(PLATFORM_SUPPORT_READ);
  const canSend = usePlatformPermission(PLATFORM_ANNOUNCEMENT_MANAGE);
  const notify = useToast();
  const [result, setResult] = useState<PageResponse<Announcement>>();
  const [page, setPage] = useState(0);
  const [error, setError] = useState<unknown>();
  const [isWriting, setIsWriting] = useState(Boolean(tenantId));
  const [stopping, setStopping] = useState<Announcement>();

  const load = useCallback(async () => {
    setError(undefined);
    try {
      setResult(await listAnnouncements(page));
    } catch (failure) {
      setError(failure);
    }
  }, [page]);

  useEffect(() => {
    if (!canManage) return;
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canManage, load]);

  if (!canManage) return <Alert>Tài khoản không có quyền gửi thông báo.</Alert>;

  return (
    <div>
      <PageHeader title="Thông báo" meta={result ? `${result.totalItems} thông báo` : undefined} actions={canSend && <Button size="sm" onClick={() => setIsWriting(true)}>Soạn thông báo</Button>} />
      <p className="mb-3 text-sm text-muted">Hiện ở đầu trang quản lý của trung tâm trong khoảng ngày đã chọn. Không gửi email hay tin nhắn, phụ huynh không nhận.</p>
      {error ? <ErrorNotice error={error} /> : null}
      {!result && !error ? <Spinner label="Đang tải thông báo" /> : null}
      {result?.items.length === 0 ? <Alert>Chưa có thông báo nào.</Alert> : null}
      {result?.items.length ? (
        <>
          <div className="ui-table-wrap">
            <table className="ui-table">
              <thead><tr><th>Nội dung</th><th>Gửi đến</th><th>Thời gian hiện</th><th>Tình trạng</th><th><span className="sr-only">Thao tác</span></th></tr></thead>
              <tbody>
                {result.items.map((item) => (
                  <tr key={item.id}>
                    <td>
                      <span className="block font-semibold">{item.level === "WARNING" ? "Cảnh báo: " : ""}{item.title}</span>
                      <span className="block whitespace-pre-line text-muted">{item.body}</span>
                    </td>
                    <td>{item.tenantName ?? "Mọi trung tâm"}<span className="block text-muted">{AUDIENCES[item.audience]}</span></td>
                    <td>{formatDate(item.startsOn)} – {formatDate(item.endsOn)}<span className="block text-muted">{item.createdByName ?? "—"}</span></td>
                    <td><Badge tone={STATES[item.state].tone}>{STATES[item.state].label}</Badge></td>
                    <td className="ui-num">
                      {canSend && (item.state === "ACTIVE" || item.state === "SCHEDULED") ? <Button variant="ghost" size="sm" aria-label={`Gỡ ${item.title}`} onClick={() => setStopping(item)}>Gỡ</Button> : null}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="mt-5 flex items-center justify-between">
            <Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button>
            <span className="text-sm text-muted">Trang {result.page + 1}</span>
            <Button variant="secondary" disabled={(page + 1) * result.size >= result.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button>
          </div>
        </>
      ) : null}

      {isWriting ? (
        <Dialog title="Soạn thông báo" onClose={() => setIsWriting(false)}>
          <AnnouncementForm tenantId={tenantId} onPublished={async () => { setIsWriting(false); notify("Đã đăng thông báo."); setPage(0); await load(); }} />
        </Dialog>
      ) : null}

      {stopping ? (
        <ConfirmDialog
          title={`Gỡ thông báo "${stopping.title}"`}
          confirmLabel="Gỡ thông báo"
          tone="danger"
          onCancel={() => setStopping(undefined)}
          onConfirm={async () => {
            await stopAnnouncement(stopping.id);
            setStopping(undefined);
            notify("Đã gỡ thông báo.");
            await load();
          }}
        >
          Trung tâm không còn thấy thông báo này. Muốn sửa nội dung thì gỡ rồi đăng lại.
        </ConfirmDialog>
      ) : null}
    </div>
  );
}

function AnnouncementForm({ tenantId, onPublished }: { tenantId?: string; onPublished: () => Promise<void> }) {
  const [target, setTarget] = useState<"ALL" | "ONE">(tenantId ? "ONE" : "ALL");
  const [center, setCenter] = useState<Center>();
  const [audience, setAudience] = useState<AnnouncementAudience>("STAFF");
  const [level, setLevel] = useState<AnnouncementLevel>("INFO");
  const [title, setTitle] = useState("");
  const [body, setBody] = useState("");
  const [startsOn, setStartsOn] = useState(() => toLocalDateInput(new Date()));
  const [endsOn, setEndsOn] = useState("");
  const [validation, setValidation] = useState("");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    if (!tenantId) return;
    let active = true;
    getTenant(tenantId)
      .then((tenant) => { if (active) setCenter({ id: tenant.id, name: tenant.name }); })
      .catch((failure) => { if (active) setError(failure); });
    return () => { active = false; };
  }, [tenantId]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setValidation("");
    setError(undefined);
    if (target === "ONE" && !center) {
      setValidation("Hãy chọn trung tâm nhận thông báo.");
      return;
    }
    if (!title.trim() || !body.trim() || !endsOn || endsOn < startsOn) {
      setValidation("Cần tiêu đề, nội dung và ngày hết hiện không trước ngày bắt đầu.");
      return;
    }
    setIsSubmitting(true);
    try {
      await publishAnnouncement({ tenantId: target === "ONE" ? center!.id : null, audience, level, title: title.trim(), body: body.trim(), startsOn, endsOn });
      await onPublished();
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="flex flex-col gap-3">
      <div className="flex flex-wrap items-center gap-2 text-sm">
        <span className="text-muted">Điền sẵn:</span>
        {TEMPLATES.map((template) => (
          <Button key={template.name} variant="ghost" size="sm" onClick={() => { setTitle(template.title); setBody(template.body); setAudience(template.audience); }}>{template.name}</Button>
        ))}
      </div>
      <div>
        <label htmlFor="announcement-target" className="mb-1 block text-sm font-semibold">Gửi đến</label>
        <select id="announcement-target" className="w-full" value={target} onChange={(event) => setTarget(event.target.value as "ALL" | "ONE")} disabled={isSubmitting}>
          <option value="ALL">Mọi trung tâm</option>
          <option value="ONE">Một trung tâm</option>
        </select>
      </div>
      {target === "ONE" ? (
        center ? (
          <p className="text-sm">Trung tâm: <strong>{center.name}</strong> <Button variant="ghost" size="sm" onClick={() => setCenter(undefined)}>Chọn trung tâm khác</Button></p>
        ) : <CenterPicker onPick={setCenter} />
      ) : null}
      <form onSubmit={submit} className="flex flex-col gap-3" aria-label="Nội dung thông báo">
        <div className="grid gap-3 sm:grid-cols-2">
          <div>
            <label htmlFor="announcement-audience" className="mb-1 block text-sm font-semibold">Người nhận</label>
            <select id="announcement-audience" className="w-full" value={audience} onChange={(event) => setAudience(event.target.value as AnnouncementAudience)} disabled={isSubmitting}>
              {Object.entries(AUDIENCES).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </div>
          <div>
            <label htmlFor="announcement-level" className="mb-1 block text-sm font-semibold">Mức</label>
            <select id="announcement-level" className="w-full" value={level} onChange={(event) => setLevel(event.target.value as AnnouncementLevel)} disabled={isSubmitting}>
              {Object.entries(LEVELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </div>
          <div>
            <label htmlFor="announcement-from" className="mb-1 block text-sm font-semibold">Hiện từ ngày</label>
            <Input id="announcement-from" type="date" required value={startsOn} onChange={(event) => setStartsOn(event.target.value)} disabled={isSubmitting} />
          </div>
          <div>
            <label htmlFor="announcement-to" className="mb-1 block text-sm font-semibold">Đến hết ngày</label>
            <Input id="announcement-to" type="date" required min={startsOn} value={endsOn} onChange={(event) => setEndsOn(event.target.value)} disabled={isSubmitting} />
          </div>
        </div>
        <div>
          <label htmlFor="announcement-title" className="mb-1 block text-sm font-semibold">Tiêu đề</label>
          <Input id="announcement-title" required maxLength={150} value={title} onChange={(event) => setTitle(event.target.value)} disabled={isSubmitting} />
        </div>
        <div>
          <label htmlFor="announcement-body" className="mb-1 block text-sm font-semibold">Nội dung</label>
          <textarea id="announcement-body" className="w-full" rows={5} required maxLength={1000} value={body} onChange={(event) => setBody(event.target.value)} disabled={isSubmitting} />
          <p className="mt-1 text-xs text-muted">Không ghi dữ liệu cá nhân hay mật khẩu: mọi người nhận đều đọc được.</p>
        </div>
        {validation ? <Alert tone="danger">{validation}</Alert> : null}
        {error ? <ErrorNotice error={error} /> : null}
        <div><Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang đăng…" : "Đăng thông báo"}</Button></div>
      </form>
    </div>
  );
}
