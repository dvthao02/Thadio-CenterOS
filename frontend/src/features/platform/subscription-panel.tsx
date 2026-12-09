"use client";

import { type FormEvent, useCallback, useEffect, useMemo, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api-error";
import { formatDate, formatVndAmount, toLocalDateInput } from "@/lib/utils";
import {
  cancelTenantSubscription,
  changeTenantSubscription,
  getTenantSubscription,
  listSubscriptionPlans,
} from "@/services/tenant-service";
import type { SubscriptionPlan, TenantSubscriptionDetail } from "@/types/tenant";

import {
  calculateSubscriptionDaysLeft,
  studentLimitLabel,
  SUBSCRIPTION_STATE_LABELS,
  SUBSCRIPTION_STATUS_LABELS,
  subscriptionStateTone,
} from "./subscription-presenter";

function addDays(date: string, days: number): string {
  const value = new Date(`${date}T00:00:00Z`);
  value.setUTCDate(value.getUTCDate() + days);
  return value.toISOString().slice(0, 10);
}

function SubscriptionError({ error }: { error: unknown }) {
  if (!(error instanceof ApiError) || ![400, 404, 409].includes(error.status)) {
    return <ErrorNotice error={error} />;
  }
  const message = error.status === 400
    ? "Thông tin kích hoạt chưa hợp lệ. Hãy kiểm tra gói, trạng thái và ngày hết hạn."
    : error.status === 404
      ? "Không tìm thấy trung tâm hoặc gói dịch vụ được yêu cầu."
      : "Không thể đổi thuê bao ở trạng thái hiện tại. Hãy tải lại thông tin rồi thử lại.";
  return <Alert tone="danger"><p className="font-semibold">{message}</p>{error.traceId ? <p className="mt-1 text-xs">Mã hỗ trợ: <code className="font-mono">{error.traceId}</code></p> : null}</Alert>;
}

export function SubscriptionPanel({ tenantId, canManage }: { tenantId: string; canManage: boolean }) {
  const [detail, setDetail] = useState<TenantSubscriptionDetail>();
  const [plans, setPlans] = useState<SubscriptionPlan[]>([]);
  const [planCode, setPlanCode] = useState("");
  const [status, setStatus] = useState<"TRIAL" | "ACTIVE">("ACTIVE");
  const [endsOn, setEndsOn] = useState("");
  const [note, setNote] = useState("");
  const [error, setError] = useState<unknown>();
  const [validation, setValidation] = useState("");
  const [message, setMessage] = useState("");
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [asking, setAsking] = useState<"change" | "cancel">();
  const [isEditing, setIsEditing] = useState(false);
  const today = useMemo(() => toLocalDateInput(new Date()), []);
  const trialMaxDate = useMemo(() => addDays(today, 90), [today]);

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try {
      const [subscription, availablePlans] = await Promise.all([
        getTenantSubscription(tenantId),
        listSubscriptionPlans(),
      ]);
      setDetail(subscription);
      setPlans(availablePlans);
      setPlanCode((current) => {
        if (availablePlans.some((plan) => plan.code === current)) return current;
        if (availablePlans.some((plan) => plan.code === subscription.effective.planCode)) return subscription.effective.planCode;
        return availablePlans[0]?.code || "";
      });
    } catch (reason) {
      setError(reason);
    } finally {
      setIsLoading(false);
    }
  }, [tenantId]);

  useEffect(() => {
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [load]);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setValidation("");
    setMessage("");
    setError(undefined);
    if (!planCode) {
      setValidation("Hãy chọn gói dịch vụ.");
      return;
    }
    if (status === "TRIAL" && (!endsOn || endsOn < today || endsOn > trialMaxDate)) {
      setValidation("Ngày hết hạn dùng thử là bắt buộc, từ hôm nay và không quá 90 ngày tới.");
      return;
    }
    setAsking("change");
  }

  async function run(action: () => Promise<TenantSubscriptionDetail>, done: string) {
    setIsSubmitting(true);
    setMessage("");
    setError(undefined);
    try {
      setDetail(await action());
      setMessage(done);
      setNote("");
      setIsEditing(false);
    } catch (reason) {
      setError(reason);
    } finally {
      setIsSubmitting(false);
      setAsking(undefined);
    }
  }

  if (isLoading) return <Card className="mt-3 p-4"><Spinner label="Đang tải thông tin thuê bao" /></Card>;
  if (!detail) return <Card className="mt-3 p-4">{error ? <SubscriptionError error={error} /> : <Alert>Chưa có thông tin thuê bao.</Alert>}</Card>;

  // Gói ngừng bán chỉ còn hiện cho trung tâm đang giữ nó.
  const choices = plans.filter((plan) => plan.isActive || plan.code === detail.subscription?.planCode);
  const selectedPlan = choices.find((plan) => plan.code === planCode) ?? choices[0];
  const daysLeft = calculateSubscriptionDaysLeft(detail.effective.endsOn, today);
  const canCancel = detail.subscription?.status === "TRIAL" || detail.subscription?.status === "ACTIVE";

  return (
    <Card className="mt-3 p-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div><h2>Thuê bao</h2><p className="mt-1 text-sm text-muted">Giá và hạn mức dưới đây là thông tin tham khảo do hệ thống cấu hình.</p></div>
        <div className="flex items-center gap-1">
          <Badge tone={subscriptionStateTone(detail.effective.state)}>{SUBSCRIPTION_STATE_LABELS[detail.effective.state]}</Badge>
          {canManage ? <IconButton icon="edit" label="Kích hoạt/đổi gói" variant="secondary" onClick={() => { setValidation(""); setMessage(""); setError(undefined); setIsEditing(true); }} /> : null}
          {canManage && canCancel ? <IconButton icon="ban" label="Ngừng thuê bao" variant="danger" disabled={isSubmitting} onClick={() => setAsking("cancel")} /> : null}
        </div>
      </div>
      <dl className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div><dt className="text-sm text-muted">Gói hiện tại</dt><dd className="mt-1 font-semibold">{detail.effective.planName}</dd></div>
        <div><dt className="text-sm text-muted">Ngày hết hạn</dt><dd className="mt-1 font-semibold">{detail.effective.endsOn ? formatDate(detail.effective.endsOn) : "Không hết hạn"}</dd></div>
        <div><dt className="text-sm text-muted">Số ngày còn lại</dt><dd className="mt-1 font-semibold">{daysLeft === null ? "Không giới hạn thời gian" : `${daysLeft} ngày`}</dd></div>
        <div><dt className="text-sm text-muted">Hạn mức học viên</dt><dd className="mt-1 font-semibold">{studentLimitLabel(detail.effective.studentLimit)}</dd></div>
      </dl>

      {message ? <Alert className="mt-4" tone="success">{message}</Alert> : null}
      {error && !isEditing ? <div className="mt-4"><SubscriptionError error={error} /></div> : null}

      {canManage && isEditing ? (
        <Dialog title="Kích hoạt/đổi gói" onClose={() => { if (!isSubmitting) setIsEditing(false); }}>
        <form onSubmit={submit} aria-label="Kích hoạt/đổi gói">
          <div className="grid gap-4">
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="subscription-plan">Gói dịch vụ</label><select id="subscription-plan" required className="w-full" value={selectedPlan?.code ?? ""} onChange={(event) => setPlanCode(event.target.value)} disabled={isSubmitting}>{choices.map((plan) => <option key={plan.code} value={plan.code}>{plan.name} · {formatVndAmount(plan.monthlyPrice)} · {studentLimitLabel(plan.studentLimit)}</option>)}</select>{selectedPlan ? <p className="mt-1 text-xs text-muted">Giá tham khảo {formatVndAmount(selectedPlan.monthlyPrice)}/tháng · {studentLimitLabel(selectedPlan.studentLimit)}</p> : null}</div>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="subscription-status">Trạng thái</label><select id="subscription-status" className="w-full" value={status} onChange={(event) => setStatus(event.target.value as "TRIAL" | "ACTIVE")} disabled={isSubmitting}><option value="TRIAL">Dùng thử</option><option value="ACTIVE">Đang hoạt động</option></select></div>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="subscription-ends-on">Ngày hết hạn {status === "TRIAL" ? "(bắt buộc)" : "(không bắt buộc)"}</label><Input id="subscription-ends-on" type="date" required={status === "TRIAL"} min={status === "TRIAL" ? today : undefined} max={status === "TRIAL" ? trialMaxDate : undefined} value={endsOn} onChange={(event) => setEndsOn(event.target.value)} disabled={isSubmitting} /><p className="mt-1 text-xs text-muted">Dùng thử tối đa 90 ngày. Gói hoạt động để trống nghĩa là không hết hạn.</p></div>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="subscription-note">Ghi chú</label><textarea id="subscription-note" className="w-full" value={note} onChange={(event) => setNote(event.target.value)} disabled={isSubmitting} /></div>
          </div>
          {validation ? <Alert className="mt-3" tone="danger">{validation}</Alert> : null}
          {error ? <div className="mt-3"><SubscriptionError error={error} /></div> : null}
          <div className="mt-4"><Button type="submit" icon="done" disabled={isSubmitting || plans.length === 0}>{isSubmitting ? "Đang cập nhật…" : "Kích hoạt/đổi gói"}</Button></div>
        </form>
        </Dialog>
      ) : null}

      {asking === "change" && selectedPlan ? (
        <ConfirmDialog
          title="Kích hoạt/đổi gói"
          confirmLabel="Xác nhận đổi gói"
          onCancel={() => setAsking(undefined)}
          onConfirm={() => run(() => changeTenantSubscription(tenantId, { planCode: selectedPlan.code, status, endsOn: endsOn || undefined, note: note.trim() || undefined }), "Đã cập nhật thuê bao và hạn mức áp dụng.")}
        >
          <p>Chuyển trung tâm sang gói {selectedPlan.name} ({status === "TRIAL" ? "Dùng thử" : "Đang hoạt động"}). Hạn mức: {studentLimitLabel(selectedPlan.studentLimit)}.</p>
          <p className="mt-2">Thao tác này thay thế thuê bao hiện tại và ảnh hưởng hạn mức tạo học viên.</p>
        </ConfirmDialog>
      ) : null}
      {asking === "cancel" ? (
        <ConfirmDialog
          title="Ngừng thuê bao"
          confirmLabel="Ngừng thuê bao"
          tone="danger"
          onCancel={() => setAsking(undefined)}
          onConfirm={() => run(() => cancelTenantSubscription(tenantId), "Đã ngừng thuê bao. Trung tâm đang dùng hạn mức gói miễn phí.")}
        >
          Trung tâm chuyển về hạn mức gói miễn phí, dữ liệu vẫn được giữ nguyên.
        </ConfirmDialog>
      ) : null}

      <section className="mt-6 border-t border-line pt-5" aria-labelledby="subscription-history-heading">
        <h3 id="subscription-history-heading" className="font-semibold">Lịch sử thuê bao</h3>
        {detail.history.length === 0 ? <Alert className="mt-3">Chưa có lịch sử thuê bao.</Alert> : <div className="ui-table-wrap mt-3"><table className="ui-table"><thead><tr><th>Gói</th><th>Trạng thái</th><th>Bắt đầu</th><th>Kết thúc</th><th>Ghi chú</th></tr></thead><tbody>{detail.history.map((item) => <tr key={item.id}><td className="font-semibold">{item.planName}</td><td>{SUBSCRIPTION_STATUS_LABELS[item.status]}</td><td>{formatDate(item.startedOn)}</td><td>{item.endsOn ? formatDate(item.endsOn) : "Không hết hạn"}</td><td>{item.note || "—"}</td></tr>)}</tbody></table></div>}
      </section>
    </Card>
  );
}
