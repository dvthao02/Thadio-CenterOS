"use client";

import { type ChangeEvent, type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { commitStudentImport, downloadStudentImportTemplate, previewStudentImport } from "@/services/student-service";
import type { ImportRowStatus, StudentImportResult } from "@/types/student";

import { isPlanLimitError, PlanLimitNotice } from "../subscription/plan-limit-notice";

const STATUS_LABELS: Record<ImportRowStatus, string> = { OK: "Hợp lệ", DUPLICATE: "Trùng", ERROR: "Lỗi" };
const STATUS_TONES: Record<ImportRowStatus, "success" | "warning" | "danger"> = { OK: "success", DUPLICATE: "warning", ERROR: "danger" };

function ImportSummary({ result }: { result: StudentImportResult }) {
  return (
    <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
      <Card className="p-4 text-center"><p className="text-2xl font-semibold">{result.totalRows}</p><p className="text-xs text-muted">Tổng số dòng</p></Card>
      <Card className="p-4 text-center"><p className="text-2xl font-semibold text-success">{result.okRows}</p><p className="text-xs text-muted">Hợp lệ</p></Card>
      <Card className="p-4 text-center"><p className="text-2xl font-semibold text-warning">{result.duplicateRows}</p><p className="text-xs text-muted">Trùng, sẽ bỏ qua</p></Card>
      <Card className="p-4 text-center"><p className="text-2xl font-semibold text-danger">{result.errorRows}</p><p className="text-xs text-muted">Có lỗi</p></Card>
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
    <div>
      <PageHeader back={{ href: "/manage/students", label: "Danh sách học viên" }} title="Nhập học viên từ CSV" meta="Luôn xem trước từng dòng trước khi ghi dữ liệu" actions={<IconButton icon="download" label={isDownloading ? "Đang tải…" : "Tải tệp mẫu"} variant="secondary" onClick={() => void downloadTemplate()} disabled={isDownloading} />} />

      <Card className="p-4">
        <form className="space-y-4" onSubmit={showPreview}>
          <div><label className="mb-2 block text-sm font-semibold" htmlFor="student-csv">Tệp CSV UTF-8</label><input id="student-csv" type="file" accept=".csv,text/csv" className="block w-full" onChange={(event) => void chooseFile(event)} disabled={isReading || isPreviewing || isCommitting} /><p className="mt-2 text-xs text-muted">Tối đa 1 MB và 2.000 dòng. Không dùng tệp .xlsx.</p></div>
          {fileName ? <Alert>Đã chọn: <strong>{fileName}</strong>. Nội dung tệp sẽ được gửi trực tiếp dưới dạng <code>text/csv</code>, không phải multipart.</Alert> : null}
          {error ? isPlanLimitError(error) ? <PlanLimitNotice error={error} /> : <ErrorNotice error={error} /> : null}
          <Button type="submit" icon="eye" disabled={!csv || isReading || isPreviewing || isCommitting}>{isReading ? "Đang đọc tệp…" : isPreviewing ? "Đang xem trước…" : "Xem trước dữ liệu"}</Button>
        </form>
      </Card>

      {committed ? <Alert tone="success" className="mt-6"><strong>Nhập hoàn tất:</strong> đã tạo {committed.counts.students} học viên, {committed.counts.guardians} người giám hộ, {committed.counts.guardianLinks} liên kết và {committed.counts.enrollments} ghi danh.</Alert> : null}

      {result ? (
        <section className="mt-6" aria-labelledby="preview-heading">
          <div className="flex flex-wrap items-end justify-between gap-3"><div><h2 id="preview-heading">{committed ? "Kết quả nhập" : "Kết quả xem trước"}</h2><p className="mt-1 text-sm text-muted">{committed ? "Dữ liệu dưới đây đã được xử lý." : "Kiểm tra lỗi trước khi nhấn Nhập."}</p></div>{result.ignoredColumns.length ? <p className="text-sm text-warning">Cột bị bỏ qua: {result.ignoredColumns.join(", ")}</p> : null}</div>
          <div className="mt-4"><ImportSummary result={result} /></div>
          <div className="ui-table-wrap mt-3"><table className="ui-table"><thead><tr><th>Dòng</th><th>Trạng thái</th><th>Học viên</th><th>Người giám hộ</th><th>Lớp</th><th>Lý do/Ghi chú</th></tr></thead><tbody>{result.rows.map((row) => <tr key={row.row}><td className="font-mono">{row.row}</td><td><Badge tone={STATUS_TONES[row.status]}>{STATUS_LABELS[row.status]}</Badge></td><td className="font-semibold">{row.fullName || "—"}</td><td>{row.guardian === "NEW" ? "Tạo mới" : row.guardian === "EXISTING" ? "Dùng hồ sơ có sẵn" : "—"}</td><td>{row.className || "—"}</td><td>{row.messages.length ? <ul className="list-disc space-y-1 pl-4">{row.messages.map((message, index) => <li key={`${row.row}-${index}`}>{message}</li>)}</ul> : "—"}</td></tr>)}</tbody></table></div>
          {!committed ? <Card className="mt-3 p-4">{preview?.errorRows ? <><Alert tone="danger"><strong>Có {preview.errorRows} dòng lỗi.</strong> Mặc định hệ thống sẽ không nhập bất kỳ dòng nào.</Alert><label className="mt-4 flex items-start gap-3 rounded-control border border-warning-line bg-warning-soft p-4 text-sm"><input className="mt-1" type="checkbox" checked={skipInvalid} onChange={(event) => setSkipInvalid(event.target.checked)} /><span><strong>Bỏ qua dòng lỗi và nhập các dòng hợp lệ</strong><span className="mt-1 block text-warning">Các dòng ERROR sẽ không được tạo. Hãy kiểm tra kỹ trước khi tiếp tục.</span></span></label></> : <Alert tone="success">Không có dòng lỗi. Các dòng trùng sẽ tự động được bỏ qua.</Alert>}<Button className="mt-4" icon="upload" onClick={() => void commit()} disabled={isCommitting || Boolean(preview?.errorRows && !skipInvalid)}>{isCommitting ? "Đang nhập…" : "Nhập học viên"}</Button></Card> : null}
        </section>
      ) : null}
    </div>
  );
}
