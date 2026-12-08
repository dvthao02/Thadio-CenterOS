"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { POPULAR_BANKS } from "@/lib/banks";
import { formatVndAmount, isIntegerVndAmount } from "@/lib/utils";
import { getPlatformSettings, listSubscriptionPlans, updateBankAccount, updatePlatformSettings, updateSubscriptionPlan } from "@/services/tenant-service";
import { PLATFORM_SETTINGS_MANAGE } from "@/types/auth";
import type { PlatformSettings, SubscriptionPlan } from "@/types/tenant";

import { usePlatformPermission } from "./platform-access";
import { studentLimitLabel } from "./subscription-presenter";

export function BillingSettings() {
  const canManage = usePlatformPermission(PLATFORM_SETTINGS_MANAGE);
  const [plans, setPlans] = useState<SubscriptionPlan[]>();
  const [settings, setSettings] = useState<PlatformSettings>();
  const [error, setError] = useState<unknown>();

  const load = useCallback(async () => {
    setError(undefined);
    try {
      const [allPlans, current] = await Promise.all([listSubscriptionPlans(), getPlatformSettings()]);
      setPlans(allPlans);
      setSettings(current);
    } catch (failure) {
      setError(failure);
    }
  }, []);

  useEffect(() => {
    if (!canManage) return;
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canManage, load]);

  if (!canManage) return <Alert>Tài khoản không có quyền sửa cài đặt.</Alert>;

  return (
    <div>
      <PageHeader title="Cài đặt" />
      {error ? <ErrorNotice error={error} /> : null}
      {(!plans || !settings) && !error ? <Spinner label="Đang tải cài đặt" /> : null}
      {plans && settings ? (
        <>
          <Card className="p-4">
            <h2>Giá và hạn mức gói</h2>
            <Alert className="mt-2" tone="warning">
              Đổi hạn mức học viên áp dụng ngay cho mọi trung tâm đang dùng gói đó. Hạ thấp không xóa học viên đã có, chỉ chặn thêm mới. Giá mới chỉ dùng cho các lần ghi thu sau.
            </Alert>
            <div className="mt-3 flex flex-col gap-3">
              {plans.map((plan) => <PlanRow key={`${plan.code}-${plan.version}`} plan={plan} onSaved={(saved) => setPlans((all) => all?.map((item) => item.code === saved.code ? saved : item))} />)}
            </div>
          </Card>
          <TrialForm key={settings.version} settings={settings} plans={plans} onSaved={setSettings} />
          <BankForm key={`bank-${settings.version}`} settings={settings} onSaved={setSettings} />
        </>
      ) : null}
    </div>
  );
}

function PlanRow({ plan, onSaved }: { plan: SubscriptionPlan; onSaved: (plan: SubscriptionPlan) => void }) {
  const isFree = plan.code === "FREE";
  const [price, setPrice] = useState(plan.monthlyPrice);
  const [limit, setLimit] = useState(plan.studentLimit === null ? "" : String(plan.studentLimit));
  const [validation, setValidation] = useState("");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const isChanged = price !== plan.monthlyPrice || limit !== (plan.studentLimit === null ? "" : String(plan.studentLimit));

  async function submit(event: FormEvent) {
    event.preventDefault();
    setValidation("");
    setError(undefined);
    if (!isIntegerVndAmount(price)) {
      setValidation("Giá phải là số nguyên đồng, không dấu chấm phẩy.");
      return;
    }
    if (limit.trim() && !/^[1-9]\d*$/.test(limit.trim())) {
      setValidation("Hạn mức phải là số nguyên lớn hơn 0, hoặc để trống nếu không giới hạn.");
      return;
    }
    const studentLimit = limit.trim() ? Number(limit.trim()) : null;
    const summary = `${formatVndAmount(price)}/tháng, ${studentLimitLabel(studentLimit)}`;
    if (!window.confirm(`Lưu gói ${plan.name}: ${summary}? Hạn mức áp dụng ngay.`)) return;
    setIsSubmitting(true);
    try {
      onSaved(await updateSubscriptionPlan(plan.code, { studentLimit, monthlyPrice: price.trim(), version: plan.version }));
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <form onSubmit={submit} className="border-t border-line pt-3" aria-label={`Gói ${plan.name}`}>
      <div className="grid items-end gap-3 sm:grid-cols-4">
        <p className="font-semibold">{plan.name}<span className="block text-sm font-normal text-muted">{plan.code}</span></p>
        <div>
          <label htmlFor={`price-${plan.code}`} className="mb-1 block text-sm font-semibold">Giá mỗi tháng (đồng)</label>
          <Input id={`price-${plan.code}`} inputMode="numeric" value={price} onChange={(event) => setPrice(event.target.value)} disabled={isSubmitting || isFree} />
        </div>
        <div>
          <label htmlFor={`limit-${plan.code}`} className="mb-1 block text-sm font-semibold">Hạn mức học viên</label>
          <Input id={`limit-${plan.code}`} inputMode="numeric" placeholder="Không giới hạn" value={limit} onChange={(event) => setLimit(event.target.value)} disabled={isSubmitting} />
        </div>
        <div><Button type="submit" variant="secondary" disabled={isSubmitting || !isChanged}>{isSubmitting ? "Đang lưu…" : "Lưu gói"}</Button></div>
      </div>
      {validation ? <Alert className="mt-2" tone="danger">{validation}</Alert> : null}
      {error ? <div className="mt-2"><ErrorNotice error={error} /></div> : null}
    </form>
  );
}

function TrialForm({ settings, plans, onSaved }: { settings: PlatformSettings; plans: SubscriptionPlan[]; onSaved: (settings: PlatformSettings) => void }) {
  const [trialDays, setTrialDays] = useState(String(settings.trialDays));
  const [trialPlanCode, setTrialPlanCode] = useState(settings.trialPlanCode);
  const [expiringDays, setExpiringDays] = useState(String(settings.expiringDays));
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(undefined);
    setIsSubmitting(true);
    try {
      onSaved(await updatePlatformSettings({ trialDays: Number(trialDays), trialPlanCode, expiringDays: Number(expiringDays), version: settings.version }));
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Card className="mt-3 p-4">
      <form onSubmit={submit}>
        <h2>Dùng thử và nhắc hạn</h2>
        <p className="mt-1 text-sm text-muted">Số ngày và gói dùng thử chỉ áp dụng cho trung tâm tạo từ bây giờ.</p>
        <div className="mt-3 grid gap-3 sm:grid-cols-3">
          <div>
            <label htmlFor="trial-days" className="mb-1 block text-sm font-semibold">Số ngày dùng thử (1–90)</label>
            <Input id="trial-days" type="number" min={1} max={90} required value={trialDays} onChange={(event) => setTrialDays(event.target.value)} disabled={isSubmitting} />
          </div>
          <div>
            <label htmlFor="trial-plan" className="mb-1 block text-sm font-semibold">Gói dùng thử</label>
            <select id="trial-plan" className="w-full" value={trialPlanCode} onChange={(event) => setTrialPlanCode(event.target.value)} disabled={isSubmitting}>
              {plans.filter((plan) => plan.code !== "FREE").map((plan) => <option key={plan.code} value={plan.code}>{plan.name}</option>)}
            </select>
          </div>
          <div>
            <label htmlFor="expiring-days" className="mb-1 block text-sm font-semibold">Báo sắp hết hạn trước (1–60 ngày)</label>
            <Input id="expiring-days" type="number" min={1} max={60} required value={expiringDays} onChange={(event) => setExpiringDays(event.target.value)} disabled={isSubmitting} />
          </div>
        </div>
        {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
        <div className="mt-3"><Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu cài đặt"}</Button></div>
      </form>
    </Card>
  );
}

function BankForm({ settings, onSaved }: { settings: PlatformSettings; onSaved: (settings: PlatformSettings) => void }) {
  const [bankBin, setBankBin] = useState(settings.bankBin ?? "");
  const [accountNumber, setAccountNumber] = useState(settings.bankAccount ?? "");
  const [accountName, setAccountName] = useState(settings.bankAccountName ?? "");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(undefined);
    setIsSubmitting(true);
    try {
      const bankName = POPULAR_BANKS.find((bank) => bank.bin === bankBin)?.name ?? settings.bankName ?? null;
      onSaved(await updateBankAccount({ bankBin, bankName, accountNumber: accountNumber.trim(), accountName: accountName.trim(), version: settings.version }));
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Card className="mt-3 p-4">
      <form onSubmit={submit} aria-label="Tài khoản nhận phí">
        <h2>Tài khoản nhận phí thuê bao</h2>
        <p className="mt-1 text-sm text-muted">Dùng cho tin nhắc phí và mã VietQR. Hãy tự quét thử một mã trước khi gửi cho khách.</p>
        <div className="mt-3 grid gap-3 sm:grid-cols-3">
          <div>
            <label htmlFor="platform-bank" className="mb-1 block text-sm font-semibold">Ngân hàng</label>
            <select id="platform-bank" required className="w-full" value={bankBin} onChange={(event) => setBankBin(event.target.value)} disabled={isSubmitting}>
              <option value="">Chọn ngân hàng</option>
              {POPULAR_BANKS.map((bank) => <option key={bank.bin} value={bank.bin}>{bank.name} ({bank.bin})</option>)}
            </select>
          </div>
          <div>
            <label htmlFor="platform-account" className="mb-1 block text-sm font-semibold">Số tài khoản</label>
            <Input id="platform-account" required minLength={4} maxLength={19} pattern="[A-Za-z0-9]+" value={accountNumber} onChange={(event) => setAccountNumber(event.target.value)} disabled={isSubmitting} />
          </div>
          <div>
            <label htmlFor="platform-account-name" className="mb-1 block text-sm font-semibold">Tên chủ tài khoản</label>
            <Input id="platform-account-name" required maxLength={100} value={accountName} onChange={(event) => setAccountName(event.target.value)} disabled={isSubmitting} />
          </div>
        </div>
        {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
        <div className="mt-3"><Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu tài khoản"}</Button></div>
      </form>
    </Card>
  );
}
