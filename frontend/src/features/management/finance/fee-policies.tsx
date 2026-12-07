"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Spinner } from "@/components/ui/spinner";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatVndAmount, isIntegerVndAmount } from "@/lib/utils";
import { createFeePolicy, listFeePolicies } from "@/services/finance-service";
import type { FeePolicy, FeePolicyType } from "@/types/management";

export function FeePolicies() {
  const [tenantId, setTenantId] = useState(""); const [items, setItems] = useState<FeePolicy[]>([]); const [name, setName] = useState(""); const [type, setType] = useState<FeePolicyType>("PER_SESSION"); const [amount, setAmount] = useState(""); const [note, setNote] = useState(""); const [error, setError] = useState<unknown>(); const [validation, setValidation] = useState(""); const [isLoading, setIsLoading] = useState(true);
  const load = useCallback(async (selected?: string) => { const active = selected || tenantId; if (!active) return; try { setItems((await listFeePolicies(active)).items); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [tenantId]);
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0); return () => clearTimeout(timer); }, [load]);
  async function create(event: FormEvent) { event.preventDefault(); setValidation(""); if (!isIntegerVndAmount(amount) || amount === "0") { setValidation("Mức học phí phải là chuỗi số nguyên VND lớn hơn 0, không có dấu phân cách."); return; } try { await createFeePolicy(tenantId, { name: name.trim(), type, amount: amount.trim(), note: note.trim() || undefined }); setName(""); setAmount(""); setNote(""); await load(); } catch (reason) { setError(reason); } }
  return <div className="mx-auto max-w-5xl"><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Học phí</p><h1 className="mt-1 text-3xl font-black">Chính sách học phí</h1><Card className="mt-6 p-5"><h2 className="text-lg font-black">Tạo chính sách</h2><form className="mt-4 grid gap-3 sm:grid-cols-2" onSubmit={create}><Input aria-label="Tên chính sách" required placeholder="Ví dụ: Tiếng Anh 150.000đ/buổi" value={name} onChange={(event) => setName(event.target.value)} /><select aria-label="Loại chính sách" className="min-h-11 rounded-xl border border-slate-300 bg-white px-3" value={type} onChange={(event) => setType(event.target.value as FeePolicyType)}><option value="PER_SESSION">Theo buổi</option><option value="MONTHLY">Theo tháng</option></select><Input aria-label="Số tiền VND" required inputMode="numeric" pattern="[0-9]+" placeholder="150000" value={amount} onChange={(event) => setAmount(event.target.value)} /><Input aria-label="Ghi chú chính sách" placeholder="Ghi chú (không bắt buộc)" value={note} onChange={(event) => setNote(event.target.value)} /><Button type="submit">Tạo chính sách</Button></form>{validation ? <Alert className="mt-3" tone="danger">{validation}</Alert> : null}</Card><div className="mt-6">{isLoading ? <Spinner label="Đang tải chính sách" /> : null}{error ? <ErrorNotice error={error} /> : null}{!isLoading && !error && items.length === 0 ? <Alert>Chưa có chính sách học phí.</Alert> : <div className="grid gap-3 sm:grid-cols-2">{items.map((item) => <Card key={item.id} className="p-5"><div className="flex justify-between gap-3"><div><h2 className="font-black">{item.name}</h2><p className="mt-1 text-sm text-slate-600">{item.type === "PER_SESSION" ? "Theo buổi" : "Theo tháng"}</p></div><strong className="text-cyan-900">{formatVndAmount(item.amount)}</strong></div>{item.note ? <p className="mt-3 text-sm text-slate-600">{item.note}</p> : null}</Card>)}</div>}</div></div>;
}
