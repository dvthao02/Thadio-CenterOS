"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { createStudent } from "@/services/student-service";

import { isPlanLimitError, PlanLimitNotice } from "../subscription/plan-limit-notice";

export function CreateStudentForm() {
  const router = useRouter();
  const [fullName, setFullName] = useState(""); const [birthDate, setBirthDate] = useState(""); const [phone, setPhone] = useState(""); const [email, setEmail] = useState(""); const [note, setNote] = useState("");
  const [error, setError] = useState<unknown>(); const [isSubmitting, setIsSubmitting] = useState(false);
  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); const tenantId = getSelectedTenantId(); setError(undefined);
    if (!tenantId) { setError(new ApiError({ message: "Chưa chọn tổ chức.", code: "TENANT_REQUIRED" })); return; }
    setIsSubmitting(true);
    try { const student = await createStudent(tenantId, { fullName: fullName.trim(), birthDate: birthDate || null, phone: phone.trim() || null, email: email.trim() || null, note: note.trim() || null }); router.replace(`/manage/students/${student.id}`); }
    catch (reason) { setError(reason); setIsSubmitting(false); }
  }
  return (
    <div className="mx-auto max-w-3xl"><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Học viên</p><h1 className="mt-2 text-3xl font-black">Thêm học viên</h1>
      <Card className="mt-6 p-5 sm:p-7"><form className="space-y-5" onSubmit={handleSubmit}>
        <div><label className="mb-1 block text-sm font-semibold" htmlFor="fullName">Họ và tên</label><Input id="fullName" required maxLength={150} value={fullName} onChange={(event) => setFullName(event.target.value)} disabled={isSubmitting} /></div>
        <div className="grid gap-4 sm:grid-cols-2"><div><label className="mb-1 block text-sm font-semibold" htmlFor="birthDate">Ngày sinh</label><Input id="birthDate" type="date" value={birthDate} onChange={(event) => setBirthDate(event.target.value)} disabled={isSubmitting} /></div><div><label className="mb-1 block text-sm font-semibold" htmlFor="phone">Số điện thoại</label><Input id="phone" type="tel" maxLength={20} value={phone} onChange={(event) => setPhone(event.target.value)} disabled={isSubmitting} /></div></div>
        <div><label className="mb-1 block text-sm font-semibold" htmlFor="email">Email</label><Input id="email" type="email" maxLength={254} value={email} onChange={(event) => setEmail(event.target.value)} disabled={isSubmitting} /></div>
        <div><label className="mb-1 block text-sm font-semibold" htmlFor="note">Ghi chú</label><textarea id="note" className="min-h-28 w-full rounded-xl border border-slate-300 bg-white px-3 py-2" maxLength={1000} value={note} onChange={(event) => setNote(event.target.value)} disabled={isSubmitting} /></div>
        {error ? isPlanLimitError(error) ? <PlanLimitNotice error={error} /> : <ErrorNotice error={error} /> : null}<div className="flex flex-wrap gap-3"><Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu học viên"}</Button><Link className="inline-flex min-h-11 items-center rounded-xl border border-slate-300 bg-white px-4 text-sm font-bold" href="/manage/students">Hủy</Link></div>
      </form></Card>
    </div>
  );
}
