"use client";

import { type FormEvent, useCallback, useEffect, useMemo, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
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
      ? "Không tìm thấy tổ chức hoặc gói dịch vụ được yêu cầu."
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

  async function submit(event: FormEvent<HTMLFormElement>) {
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
    const selectedPlan = plans.find((plan) => plan.code === planCode);
    const statusLabel = status === "TRIAL" ? "Dùng thử" : "Đang hoạt động";
    const confirmation = [
      `Xác nhận chuyển tổ chức sang gói ${selectedPlan?.name ?? planCode} (${statusLabel})?`,
      `Hạn mức: ${studentLimitLabel(selectedPlan?.studentLimit ?? null)}.`,
      "Thao tác này thay thế thuê bao hiện tại và ảnh hưởng hạn mức tạo học viên.",
    ].join("\n");
    if (!window.confirm(confirmation)) return;

    setIsSubmitting(true);
    try {
      setDetail(await changeTenantSubscription(tenantId, {
        planCode,
        status,
        endsOn: endsOn || undefined,
        note: note.trim() || undefined,
      }));
      setMessage("Đã cập nhật thuê bao và hạn mức áp dụng.");
      setNote("");
    } catch (reason) {
      setError(reason);
    } finally {
      setIsSubmitting(false);
    }
  }

  async function cancel() {
    if (!window.confirm("Ngừng thuê bao hiện tại? Tổ chức sẽ chuyển về hạn mức gói miễn phí, dữ liệu vẫn được giữ nguyên.")) return;
    setIsSubmitting(true);
    setMessage("");
    setError(undefined);
    try {
      setDetail(await cancelTenantSubscription(tenantId));
      setMessage("Đã ngừng thuê bao. Tổ chức đang dùng hạn mức gói miễn phí.");
    } catch (reason) {
      setError(reason);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (isLoading) return <Card className="mt-5 p-5"><Spinner label="Đang tải thông tin thuê bao" /></Card>;
  if (!detail) return <Card className="mt-5 p-5">{error ? <SubscriptionError error={error} /> : <Alert>Chưa có thông tin thuê bao.</Alert>}</Card>;

  const selectedPlan = plans.find((plan) => plan.code === planCode);
  const daysLeft = calculateSubscriptionDaysLeft(detail.effective.endsOn, today);
  const canCancel = detail.subscription?.status === "TRIAL" || detail.subscription?.status === "ACTIVE";

  return (
    <Card className="mt-5 p-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div><h2 className="text-lg font-bold">Thuê bao</h2><p className="mt-1 text-sm text-slate-600">Giá và hạn mức dưới đây là thông tin tham khảo do hệ thống cấu hình.</p></div>
        <span className={`rounded-full px-3 py-1.5 text-sm font-bold ${subscriptionStateTone(detail.effective.state)}`}>{SUBSCRIPTION_STATE_LABELS[detail.effective.state]}</span>
      </div>
      <dl className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div><dt className="text-sm text-slate-500">Gói hiện tại</dt><dd className="mt-1 font-bold">{detail.effective.planName}</dd></div>
        <div><dt className="text-sm text-slate-500">Ngày hết hạn</dt><dd className="mt-1 font-bold">{detail.effective.endsOn ? formatDate(detail.effective.endsOn) : "Không hết hạn"}</dd></div>
        <div><dt className="text-sm text-slate-500">Số ngày còn lại</dt><dd className="mt-1 font-bold">{daysLeft === null ? "Không giới hạn thời gian" : `${daysLeft} ngày`}</dd></div>
        <div><dt className="text-sm text-slate-500">Hạn mức học viên</dt><dd className="mt-1 font-bold">{studentLimitLabel(detail.effective.studentLimit)}</dd></div>
      </dl>

      {message ? <Alert className="mt-4" tone="success">{message}</Alert> : null}
      {error ? <div className="mt-4"><SubscriptionError error={error} /></div> : null}

      {canManage ? (
        <form className="mt-6 border-t border-slate-200 pt-5" onSubmit={submit}>
          <h3 className="font-bold">Kích hoạt/đổi gói</h3>
          <div className="mt-4 grid gap-4 sm:grid-cols-2">
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="subscription-plan">Gói dịch vụ</label><select id="subscription-plan" required className="min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3" value={planCode} onChange={(event) => setPlanCode(event.target.value)} disabled={isSubmitting}>{plans.map((plan) => <option key={plan.code} value={plan.code}>{plan.name} · {formatVndAmount(plan.monthlyPrice)} · {studentLimitLabel(plan.studentLimit)}</option>)}</select>{selectedPlan ? <p className="mt-1 text-xs text-slate-500">Giá tham khảo {formatVndAmount(selectedPlan.monthlyPrice)}/tháng · {studentLimitLabel(selectedPlan.studentLimit)}</p> : null}</div>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="subscription-status">Trạng thái</label><select id="subscription-status" className="min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3" value={status} onChange={(event) => setStatus(event.target.value as "TRIAL" | "ACTIVE")} disabled={isSubmitting}><option value="TRIAL">Dùng thử</option><option value="ACTIVE">Đang hoạt động</option></select></div>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="subscription-ends-on">Ngày hết hạn {status === "TRIAL" ? "(bắt buộc)" : "(không bắt buộc)"}</label><Input id="subscription-ends-on" type="date" required={status === "TRIAL"} min={status === "TRIAL" ? today : undefined} max={status === "TRIAL" ? trialMaxDate : undefined} value={endsOn} onChange={(event) => setEndsOn(event.target.value)} disabled={isSubmitting} /><p className="mt-1 text-xs text-slate-500">Dùng thử tối đa 90 ngày. Gói hoạt động để trống nghĩa là không hết hạn.</p></div>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="subscription-note">Ghi chú</label><textarea id="subscription-note" className="min-h-24 w-full rounded-xl border border-slate-300 bg-white px-3 py-2" value={note} onChange={(event) => setNote(event.target.value)} disabled={isSubmitting} /></div>
          </div>
          {validation ? <Alert className="mt-3" tone="danger">{validation}</Alert> : null}
          <div className="mt-4 flex flex-wrap gap-3"><Button type="submit" disabled={isSubmitting || plans.length === 0}>{isSubmitting ? "Đang cập nhật…" : "Kích hoạt/đổi gói"}</Button>{canCancel ? <Button type="button" variant="danger" disabled={isSubmitting} onClick={() => void cancel()}>Ngừng thuê bao</Button> : null}</div>
        </form>
      ) : null}

      <section className="mt-6 border-t border-slate-200 pt-5" aria-labelledby="subscription-history-heading">
        <h3 id="subscription-history-heading" className="font-bold">Lịch sử thuê bao</h3>
        {detail.history.length === 0 ? <Alert className="mt-3">Chưa có lịch sử thuê bao.</Alert> : <div className="mt-3 overflow-x-auto rounded-xl border border-slate-200"><table className="min-w-full text-left text-sm"><thead className="bg-slate-50 text-slate-600"><tr><th className="p-3">Gói</th><th className="p-3">Trạng thái</th><th className="p-3">Bắt đầu</th><th className="p-3">Kết thúc</th><th className="p-3">Ghi chú</th></tr></thead><tbody className="divide-y divide-slate-200">{detail.history.map((item) => <tr key={item.id}><td className="p-3 font-semibold">{item.planName}</td><td className="p-3">{SUBSCRIPTION_STATUS_LABELS[item.status]}</td><td className="p-3">{formatDate(item.startedOn)}</td><td className="p-3">{item.endsOn ? formatDate(item.endsOn) : "Không hết hạn"}</td><td className="p-3 text-slate-600">{item.note || "—"}</td></tr>)}</tbody></table></div>}
      </section>
    </Card>
  );
}
