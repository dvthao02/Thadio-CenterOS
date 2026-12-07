"use client";

import Link from "next/link";
import { type ChangeEvent, type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { commitStudentImport, downloadStudentImportTemplate, previewStudentImport } from "@/services/student-service";
import type { ImportRowStatus, StudentImportResult } from "@/types/student";

import { isPlanLimitError, PlanLimitNotice } from "../subscription/plan-limit-notice";

const STATUS_LABELS: Record<ImportRowStatus, string> = { OK: "Hợp lệ", DUPLICATE: "Trùng", ERROR: "Lỗi" };
const STATUS_TONES: Record<ImportRowStatus, string> = { OK: "bg-emerald-50 text-emerald-800", DUPLICATE: "bg-amber-50 text-amber-800", ERROR: "bg-red-50 text-red-800" };

function ImportSummary({ result }: { result: StudentImportResult }) {
  return (
    <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
      <Card className="p-4 text-center"><p className="text-2xl font-black">{result.totalRows}</p><p className="text-xs text-slate-600">Tổng số dòng</p></Card>
      <Card className="p-4 text-center"><p className="text-2xl font-black text-emerald-700">{result.okRows}</p><p className="text-xs text-slate-600">Hợp lệ</p></Card>
      <Card className="p-4 text-center"><p className="text-2xl font-black text-amber-700">{result.duplicateRows}</p><p className="text-xs text-slate-600">Trùng, sẽ bỏ qua</p></Card>
      <Card className="p-4 text-center"><p className="text-2xl font-black text-red-700">{result.errorRows}</p><p className="text-xs text-slate-600">Có lỗi</p></Card>
    </div>
  );
}

export function StudentImport() {
  const [fileName, setFileName] = useState("");
  const [csv, setCsv] = useState("");
  const [preview, setPreview] = useState<StudentImportResult>();
  const [committed, setCommitted] = useState<StudentImportResult>();
  const [skipInvalid, setSkipInvalid] = useState(false);
  const [error, setError] = useState<unknown>();
  const [isReading, setIsReading] = useState(false);
  const [isPreviewing, setIsPreviewing] = useState(false);
  const [isCommitting, setIsCommitting] = useState(false);
  const [isDownloading, setIsDownloading] = useState(false);

  function tenantIdOrError(): string | null {
    const tenantId = getSelectedTenantId();
    if (!tenantId) setError(new ApiError({ message: "Chưa chọn tổ chức.", code: "TENANT_REQUIRED" }));
    return tenantId;
  }

  async function chooseFile(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    setPreview(undefined); setCommitted(undefined); setSkipInvalid(false); setError(undefined); setCsv(""); setFileName("");
    if (!file) return;
    if (file.size > 1024 * 1024) { setError(new ApiError({ message: "Tệp CSV vượt quá giới hạn 1 MB.", code: "CSV_TOO_LARGE" })); return; }
    setIsReading(true);
    try { setCsv(await file.text()); setFileName(file.name); }
    catch { setError(new ApiError({ message: "Không thể đọc tệp đã chọn.", code: "CSV_READ_FAILED" })); }
    finally { setIsReading(false); }
  }

  async function downloadTemplate() {
    const tenantId = tenantIdOrError(); if (!tenantId) return;
    setIsDownloading(true); setError(undefined);
    try {
      const blob = await downloadStudentImportTemplate(tenantId);
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement("a"); anchor.href = url; anchor.download = "mau-nhap-hoc-vien.csv"; anchor.click(); URL.revokeObjectURL(url);
    } catch (reason) { setError(reason); }
    finally { setIsDownloading(false); }
  }

  async function showPreview(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); const tenantId = tenantIdOrError(); if (!tenantId || !csv) return;
    setIsPreviewing(true); setError(undefined); setCommitted(undefined);
    try { setPreview(await previewStudentImport(tenantId, csv)); }
    catch (reason) { setError(reason); }
    finally { setIsPreviewing(false); }
  }

  async function commit() {
    const tenantId = tenantIdOrError(); if (!tenantId || !csv || !preview) return;
    setIsCommitting(true); setError(undefined);
    try { setCommitted(await commitStudentImport(tenantId, csv, skipInvalid)); }
    catch (reason) { setError(reason); }
    finally { setIsCommitting(false); }
  }

  const result = committed ?? preview;
  return (
    <div className="mx-auto max-w-6xl">
      <Link className="text-sm font-bold text-cyan-800 hover:underline" href="/manage/students">← Danh sách học viên</Link>
      <div className="mt-4 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between"><div><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Nhập dữ liệu</p><h1 className="mt-1 text-3xl font-black">Nhập học viên từ CSV</h1><p className="mt-2 text-slate-600">Luôn xem trước từng dòng trước khi ghi dữ liệu.</p></div><Button variant="secondary" onClick={() => void downloadTemplate()} disabled={isDownloading}>{isDownloading ? "Đang tải…" : "Tải tệp mẫu"}</Button></div>

      <Card className="mt-6 p-5 sm:p-7">
        <form className="space-y-4" onSubmit={showPreview}>
          <div><label className="mb-2 block text-sm font-semibold" htmlFor="student-csv">Tệp CSV UTF-8</label><input id="student-csv" type="file" accept=".csv,text/csv" className="block min-h-11 w-full rounded-xl border border-slate-300 bg-white p-2 text-sm file:mr-3 file:rounded-lg file:border-0 file:bg-cyan-50 file:px-3 file:py-2 file:font-bold file:text-cyan-900" onChange={(event) => void chooseFile(event)} disabled={isReading || isPreviewing || isCommitting} /><p className="mt-2 text-xs text-slate-500">Tối đa 1 MB và 2.000 dòng. Không dùng tệp .xlsx.</p></div>
          {fileName ? <Alert>Đã chọn: <strong>{fileName}</strong>. Nội dung tệp sẽ được gửi trực tiếp dưới dạng <code>text/csv</code>, không phải multipart.</Alert> : null}
          {error ? isPlanLimitError(error) ? <PlanLimitNotice error={error} /> : <ErrorNotice error={error} /> : null}
          <Button type="submit" disabled={!csv || isReading || isPreviewing || isCommitting}>{isReading ? "Đang đọc tệp…" : isPreviewing ? "Đang xem trước…" : "Xem trước dữ liệu"}</Button>
        </form>
      </Card>

      {committed ? <Alert tone="success" className="mt-6"><strong>Nhập hoàn tất:</strong> đã tạo {committed.counts.students} học viên, {committed.counts.guardians} người giám hộ, {committed.counts.guardianLinks} liên kết và {committed.counts.enrollments} ghi danh.</Alert> : null}

      {result ? (
        <section className="mt-6" aria-labelledby="preview-heading">
          <div className="flex flex-wrap items-end justify-between gap-3"><div><h2 id="preview-heading" className="text-2xl font-black">{committed ? "Kết quả nhập" : "Kết quả xem trước"}</h2><p className="mt-1 text-sm text-slate-600">{committed ? "Dữ liệu dưới đây đã được xử lý." : "Kiểm tra lỗi trước khi nhấn Nhập."}</p></div>{result.ignoredColumns.length ? <p className="text-sm text-amber-800">Cột bị bỏ qua: {result.ignoredColumns.join(", ")}</p> : null}</div>
          <div className="mt-4"><ImportSummary result={result} /></div>
          <div className="mt-4 overflow-x-auto rounded-2xl border border-slate-200 bg-white"><table className="min-w-full text-left text-sm"><thead className="bg-slate-50 text-slate-600"><tr><th className="p-3">Dòng</th><th className="p-3">Trạng thái</th><th className="p-3">Học viên</th><th className="p-3">Người giám hộ</th><th className="p-3">Lớp</th><th className="p-3">Lý do/Ghi chú</th></tr></thead><tbody className="divide-y divide-slate-200">{result.rows.map((row) => <tr key={row.row}><td className="p-3 font-mono">{row.row}</td><td className="p-3"><span className={`rounded-full px-2 py-1 text-xs font-bold ${STATUS_TONES[row.status]}`}>{STATUS_LABELS[row.status]}</span></td><td className="p-3 font-semibold">{row.fullName || "—"}</td><td className="p-3">{row.guardian === "NEW" ? "Tạo mới" : row.guardian === "EXISTING" ? "Dùng hồ sơ có sẵn" : "—"}</td><td className="p-3">{row.className || "—"}</td><td className="p-3 text-slate-600">{row.messages.length ? <ul className="list-disc space-y-1 pl-4">{row.messages.map((message, index) => <li key={`${row.row}-${index}`}>{message}</li>)}</ul> : "—"}</td></tr>)}</tbody></table></div>
          {!committed ? <Card className="mt-5 p-5">{preview?.errorRows ? <><Alert tone="danger"><strong>Có {preview.errorRows} dòng lỗi.</strong> Mặc định hệ thống sẽ không nhập bất kỳ dòng nào.</Alert><label className="mt-4 flex items-start gap-3 rounded-xl border border-amber-300 bg-amber-50 p-4 text-sm"><input className="mt-1" type="checkbox" checked={skipInvalid} onChange={(event) => setSkipInvalid(event.target.checked)} /><span><strong>Bỏ qua dòng lỗi và nhập các dòng hợp lệ</strong><span className="mt-1 block text-amber-900">Các dòng ERROR sẽ không được tạo. Hãy kiểm tra kỹ trước khi tiếp tục.</span></span></label></> : <Alert tone="success">Không có dòng lỗi. Các dòng trùng sẽ tự động được bỏ qua.</Alert>}<Button className="mt-4" onClick={() => void commit()} disabled={isCommitting || Boolean(preview?.errorRows && !skipInvalid)}>{isCommitting ? "Đang nhập…" : "Nhập học viên"}</Button></Card> : null}
        </section>
      ) : null}
    </div>
  );
}
