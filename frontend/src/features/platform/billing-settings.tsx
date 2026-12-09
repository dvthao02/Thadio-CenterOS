"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { POPULAR_BANKS } from "@/lib/banks";
import { getPlatformSettings, listSubscriptionPlans, updateBankAccount, updatePlatformSettings } from "@/services/tenant-service";
import { PLATFORM_SETTINGS_MANAGE } from "@/types/auth";
import type { PlatformSettings, SubscriptionPlan } from "@/types/tenant";

import { usePlatformPermission } from "./platform-access";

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
          <p className="mb-3 text-sm text-muted">Giá, hạn mức và việc ngừng bán nằm ở trang <Link className="ui-link" href="/platform/plans">Gói dịch vụ</Link>.</p>
          <TrialForm key={settings.version} settings={settings} plans={plans} onSaved={setSettings} />
          <BankForm key={`bank-${settings.version}`} settings={settings} onSaved={setSettings} />
        </>
      ) : null}
    </div>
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
              {plans.filter((plan) => plan.code !== "FREE" && (plan.isActive || plan.code === settings.trialPlanCode)).map((plan) => <option key={plan.code} value={plan.code}>{plan.name}</option>)}
            </select>
          </div>
          <div>
            <label htmlFor="expiring-days" className="mb-1 block text-sm font-semibold">Báo sắp hết hạn trước (1–60 ngày)</label>
            <Input id="expiring-days" type="number" min={1} max={60} required value={expiringDays} onChange={(event) => setExpiringDays(event.target.value)} disabled={isSubmitting} />
          </div>
        </div>
        {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
        <div className="mt-3"><Button type="submit" icon="save" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu cài đặt"}</Button></div>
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
        <div className="mt-3"><Button type="submit" icon="save" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu tài khoản"}</Button></div>
      </form>
    </Card>
  );
}
