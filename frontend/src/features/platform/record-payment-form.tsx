"use client";

import Link from "next/link";
import { type FormEvent, useEffect, useRef, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDate, formatVndAmount, isIntegerVndAmount, toLocalDateInput } from "@/lib/utils";
import { previewSaasPayment, recordSaasPayment } from "@/services/payment-service";
import { getTenant, getTenantSubscription, listSubscriptionPlans } from "@/services/tenant-service";
import { PLATFORM_BILLING_RECORD } from "@/types/auth";
import type { PaymentMethod, SaasPayment, SaasPaymentPreview } from "@/types/payment";
import type { SubscriptionPlan } from "@/types/tenant";

import { CenterPicker, type Center } from "./center-picker";
import { PAYMENT_METHOD_LABELS } from "./payment-list";
import { usePlatformPermission } from "./platform-access";

/** Có `onSaved` = đang nằm trong ngăn trượt: bỏ tiêu đề trang, cha lo thông báo và đóng. */
export function RecordPaymentForm({ tenantId, onSaved }: { tenantId?: string; onSaved?: (payment: SaasPayment) => void }) {
  const canRecord = usePlatformPermission(PLATFORM_BILLING_RECORD);
  const [center, setCenter] = useState<Center>();
  const [plans, setPlans] = useState<SubscriptionPlan[]>();
  const [pickedPlan, setPickedPlan] = useState<string>();
  const [livePlan, setLivePlan] = useState<{ centerId: string; code?: string }>();
  const [months, setMonths] = useState("1");
  const [discount, setDiscount] = useState("");
  const [typedAmount, setTypedAmount] = useState<string>();
  const [method, setMethod] = useState<PaymentMethod>("BANK_TRANSFER");
  const [receivedOn, setReceivedOn] = useState(() => toLocalDateInput(new Date()));
  const [note, setNote] = useState("");
  const [preview, setPreview] = useState<{ key: string; value: SaasPaymentPreview }>();
  const [error, setError] = useState<unknown>();
  const [validation, setValidation] = useState("");
  const [saved, setSaved] = useState<SaasPayment>();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const requestKey = useRef("");

  // Chọn sẵn đúng gói trung tâm đang dùng: gia hạn là việc thường gặp, đổi gói phải là chủ ý.
  const liveCode = center && livePlan?.centerId === center.id ? livePlan.code : undefined;
  // Gói ngừng bán chỉ hiện cho trung tâm đang dùng nó (để gia hạn).
  const choices = plans?.filter((plan) => plan.isActive || plan.code === liveCode);
  const defaultPlan = center && livePlan?.centerId === center.id ? (choices?.find((plan) => plan.code === liveCode) ?? choices?.[0])?.code : undefined;
  const planCode = pickedPlan ?? defaultPlan ?? "";
  const monthCount = /^\d{1,2}$/.test(months) ? Number(months) : 0;
  const discountPercent = discount.trim() === "" ? 0 : /^\d{1,2}$/.test(discount.trim()) ? Number(discount.trim()) : -1;
  const previewKey = center && planCode && monthCount >= 1 && monthCount <= 36 && discountPercent >= 0 ? `${center.id}|${planCode}|${monthCount}|${discountPercent}` : "";
  const current = preview && preview.key === previewKey ? preview.value : undefined;
  const amount = typedAmount ?? current?.suggestedAmount ?? "";

  useEffect(() => {
    if (!canRecord) return;
    let active = true;
    Promise.all([listSubscriptionPlans(), tenantId ? getTenant(tenantId) : undefined])
      .then(([all, tenant]) => {
        if (!active) return;
        const payable = all.filter((plan) => plan.code !== "FREE");
        setPlans(payable);
        if (tenant) setCenter({ id: tenant.id, name: tenant.name });
      })
      .catch((failure) => { if (active) setError(failure); });
    return () => { active = false; };
  }, [canRecord, tenantId]);

  useEffect(() => {
    if (!center) return;
    let active = true;
    getTenantSubscription(center.id)
      .then((detail) => { if (active) setLivePlan({ centerId: center.id, code: detail.subscription?.planCode }); })
      .catch(() => { if (active) setLivePlan({ centerId: center.id }); });
    return () => { active = false; };
  }, [center]);

  useEffect(() => {
    if (!previewKey) return;
    let active = true;
    const [id, plan, count, percent] = previewKey.split("|");
    previewSaasPayment(id, plan, Number(count), Number(percent))
      .then((value) => { if (active) setPreview({ key: previewKey, value }); })
      .catch((failure) => { if (active) setError(failure); });
    return () => { active = false; };
  }, [previewKey]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!center || !current) return;
    setValidation("");
    setError(undefined);
    if (!isIntegerVndAmount(amount) || /^0+$/.test(amount.trim())) {
      setValidation("Số tiền phải là số nguyên đồng lớn hơn 0, không dấu chấm phẩy.");
      return;
    }
    // Giữ nguyên khóa cho tới khi ghi thành công: bấm lại sau lỗi mạng không tạo khoản thu thứ hai.
    if (!requestKey.current) requestKey.current = crypto.randomUUID();
    setIsSubmitting(true);
    try {
      const payment = await recordSaasPayment(center.id, requestKey.current, {
        planCode, months: monthCount, amount: amount.trim(), method, receivedOn: receivedOn || undefined, note: note.trim() || undefined,
      });
      requestKey.current = "";
      if (onSaved) onSaved(payment);
      else setSaved(payment);
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (!canRecord) return <Alert>Tài khoản không có quyền ghi thu.</Alert>;

  if (saved) {
    return (
      <div>
        <PageHeader title="Ghi thu" back={{ href: "/platform/payments", label: "Thanh toán" }} />
        <Alert tone="success">
          Đã ghi thu {formatVndAmount(saved.amount)} của {saved.tenantName}. Gói {saved.planName} dùng đến hết ngày {saved.endsOn ? formatDate(saved.endsOn) : "—"}.
        </Alert>
        <p className="mt-3 flex flex-wrap gap-4">
          <Link className="ui-link" href={`/platform/payments/${saved.id}`}>Mở phiếu thu để in</Link>
          <Link className="ui-link" href="/platform/payments">Xem danh sách thanh toán</Link>
        </p>
      </div>
    );
  }

  return (
    <div>
      {onSaved ? null : <PageHeader title="Ghi thu" back={{ href: "/platform/payments", label: "Thanh toán" }} />}

      {!center && !tenantId ? <CenterPicker onPick={setCenter} /> : null}

      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {!plans && !error ? <Spinner label="Đang tải gói dịch vụ" /> : null}

      {center && plans ? (
        <Card className="mt-3 p-4">
          <form onSubmit={submit}>
            <h2 className="font-semibold">{center.name}</h2>
            {!tenantId ? <Button variant="ghost" size="sm" onClick={() => { setCenter(undefined); setPickedPlan(undefined); setTypedAmount(undefined); }}>Chọn trung tâm khác</Button> : null}
            <div className="mt-4 grid gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="payment-plan" className="mb-1 block text-sm font-semibold">Gói dịch vụ</label>
                <select id="payment-plan" className="w-full" value={planCode} onChange={(event) => { setPickedPlan(event.target.value); setTypedAmount(undefined); }} disabled={isSubmitting}>
                  {(choices ?? []).map((plan) => <option key={plan.code} value={plan.code}>{plan.name} · {formatVndAmount(plan.monthlyPrice)}/tháng</option>)}
                </select>
              </div>
              <div>
                <label htmlFor="payment-months" className="mb-1 block text-sm font-semibold">Số tháng (1–36)</label>
                <Input id="payment-months" type="number" min={1} max={36} required value={months} onChange={(event) => { setMonths(event.target.value); setTypedAmount(undefined); }} disabled={isSubmitting} />
              </div>
              <div>
                <label htmlFor="payment-discount" className="mb-1 block text-sm font-semibold">Giảm giá (%)</label>
                <Input id="payment-discount" inputMode="numeric" maxLength={2} placeholder="0" value={discount} onChange={(event) => { setDiscount(event.target.value); setTypedAmount(undefined); }} disabled={isSubmitting} />
                {discountPercent < 0 ? <p className="mt-1 text-xs text-muted">Nhập số từ 0 đến 99.</p> : null}
              </div>
              <div>
                <label htmlFor="payment-amount" className="mb-1 block text-sm font-semibold">Số tiền đã nhận (đồng)</label>
                <Input id="payment-amount" inputMode="numeric" required value={amount} onChange={(event) => setTypedAmount(event.target.value)} disabled={isSubmitting} />
                {amount && isIntegerVndAmount(amount) ? <p className="mt-1 text-xs text-muted">{formatVndAmount(amount)}{current && amount !== current.listAmount ? ` · giá niêm yết ${formatVndAmount(current.listAmount)}` : ""}</p> : null}
              </div>
              <div>
                <label htmlFor="payment-method" className="mb-1 block text-sm font-semibold">Hình thức</label>
                <select id="payment-method" className="w-full" value={method} onChange={(event) => setMethod(event.target.value as PaymentMethod)} disabled={isSubmitting}>
                  {Object.entries(PAYMENT_METHOD_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
              </div>
              <div>
                <label htmlFor="payment-received-on" className="mb-1 block text-sm font-semibold">Ngày nhận tiền</label>
                <Input id="payment-received-on" type="date" required max={toLocalDateInput(new Date())} value={receivedOn} onChange={(event) => setReceivedOn(event.target.value)} disabled={isSubmitting} />
              </div>
              <div>
                <label htmlFor="payment-note" className="mb-1 block text-sm font-semibold">Ghi chú (ví dụ mã giao dịch)</label>
                <Input id="payment-note" maxLength={500} value={note} onChange={(event) => setNote(event.target.value)} disabled={isSubmitting} />
              </div>
            </div>

            {current ? (
              <Alert className="mt-4" tone={current.keepsRemainingDays ? "info" : "warning"}>
                {current.currentPlanName
                  ? `Hiện tại: ${current.currentPlanName}${current.currentEndsOn ? `, hết hạn ${formatDate(current.currentEndsOn)}` : ", không thời hạn"}. `
                  : "Hiện chưa có thuê bao. "}
                Sau khi ghi thu: dùng đến hết ngày {formatDate(current.newEndsOn)}.
                {current.keepsRemainingDays ? "" : " Đổi sang gói khác nên số ngày còn lại của gói cũ không được cộng dồn."}
                {current.currentPlanName && !current.currentEndsOn && current.currentState === "ACTIVE" ? " Gói đang không thời hạn sẽ chuyển thành có thời hạn." : ""}
              </Alert>
            ) : null}
            {validation ? <Alert className="mt-3" tone="danger">{validation}</Alert> : null}
            <div className="mt-4">
              <Button type="submit" icon="done" disabled={isSubmitting || !current}>{isSubmitting ? "Đang ghi…" : "Ghi thu và gia hạn"}</Button>
            </div>
          </form>
        </Card>
      ) : null}
    </div>
  );
}
