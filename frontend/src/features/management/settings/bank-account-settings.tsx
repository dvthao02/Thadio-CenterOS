"use client";

import { type FormEvent, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Spinner } from "@/components/ui/spinner";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { getBankAccount, saveBankAccount } from "@/services/settings-service";

// Danh sách tiện dụng cho pilot; cần đối chiếu danh sách NAPAS chính thức trước khi phát hành.
export const POPULAR_BANKS = [
  { bin: "970415", name: "VietinBank" }, { bin: "970436", name: "Vietcombank" }, { bin: "970422", name: "MB" },
  { bin: "970407", name: "Techcombank" }, { bin: "970418", name: "BIDV" }, { bin: "970405", name: "Agribank" },
] as const;

export function BankAccountSettings() {
  const { membership } = useSelectedMembership(); const canSave = membership?.permissions.includes("settings.manage") ?? false;
  const [tenantId, setTenantId] = useState(""); const [bankBin, setBankBin] = useState(""); const [bankName, setBankName] = useState(""); const [accountNumber, setAccountNumber] = useState(""); const [accountName, setAccountName] = useState(""); const [error, setError] = useState<unknown>(); const [message, setMessage] = useState(""); const [isLoading, setIsLoading] = useState(true);
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setIsLoading(false); return; } setTenantId(selected); getBankAccount(selected).then((value) => { setBankBin(value.bankBin); setBankName(value.bankName ?? ""); setAccountNumber(value.accountNumber); setAccountName(value.accountName); }).catch((reason: unknown) => { if (!(reason instanceof ApiError && reason.status === 404)) setError(reason); }).finally(() => setIsLoading(false)); }, 0); return () => clearTimeout(timer); }, []);
  function chooseBank(bin: string) { setBankBin(bin); setBankName(POPULAR_BANKS.find((item) => item.bin === bin)?.name ?? ""); }
  async function save(event: FormEvent) { event.preventDefault(); setError(undefined); try { const value = await saveBankAccount(tenantId, { bankBin, bankName: bankName || null, accountNumber: accountNumber.trim(), accountName: accountName.trim() }); setBankName(value.bankName ?? ""); setMessage("Đã lưu tài khoản nhận tiền."); } catch (reason) { setError(reason); } }
  if (isLoading) return <Spinner label="Đang tải cài đặt ngân hàng" />;
  return <div className="mx-auto max-w-3xl"><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Cài đặt</p><h1 className="mt-1 text-3xl font-black">Tài khoản ngân hàng</h1><p className="mt-2 text-slate-600">Thông tin này dùng để tạo VietQR cho hóa đơn còn nợ. ClassOS không lưu mật khẩu hay khóa ngân hàng.</p><Card className="mt-6 p-5"><form className="space-y-4" onSubmit={save}><div><label className="mb-1 block text-sm font-semibold" htmlFor="bank-bin">Ngân hàng</label><select id="bank-bin" required className="min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3" value={bankBin} onChange={(event) => chooseBank(event.target.value)}><option value="">Chọn ngân hàng</option>{POPULAR_BANKS.map((bank) => <option key={bank.bin} value={bank.bin}>{bank.name} ({bank.bin})</option>)}</select><p className="mt-1 text-xs text-amber-800">Cần đối chiếu danh sách BIN chính thức của NAPAS trước khi phát hành.</p></div><div><label className="mb-1 block text-sm font-semibold" htmlFor="account-number">Số tài khoản</label><Input id="account-number" required minLength={4} maxLength={19} pattern="[A-Za-z0-9]+" value={accountNumber} onChange={(event) => setAccountNumber(event.target.value)} /></div><div><label className="mb-1 block text-sm font-semibold" htmlFor="account-name">Tên chủ tài khoản</label><Input id="account-name" required value={accountName} onChange={(event) => setAccountName(event.target.value)} /></div>{error ? <ErrorNotice error={error} /> : null}{message ? <Alert tone="success">{message}</Alert> : null}{canSave ? <Button type="submit">Lưu tài khoản</Button> : <Alert>Bạn có thể xem nhưng chỉ chủ tổ chức có quyền thay đổi tài khoản ngân hàng.</Alert>}</form></Card></div>;
}
