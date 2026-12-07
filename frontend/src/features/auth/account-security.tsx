"use client";

import Image from "next/image";
import { useRouter } from "next/navigation";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api-error";
import { confirmMfa, disableMfa, enrollMfa, getMfaStatus } from "@/services/auth-service";
import type { MfaEnrollment, MfaStatus } from "@/types/auth";

type SecurityView = "overview" | "enroll" | "recovery" | "disable";

export function formatMfaSecret(secret: string): string {
  return secret.replace(/\s+/g, "").match(/.{1,4}/g)?.join(" ") ?? secret;
}

export function recoveryCodesText(codes: string[]): string {
  return ["Mã khôi phục ClassOS", "Lưu ở nơi an toàn. Mỗi mã chỉ dùng một lần.", "", ...codes].join("\n");
}

function qrSvgDataUrl(qrSvg: string): string | null {
  // Không đưa SVG vào DOM như HTML. Chỉ SVG do backend tạo và có tiền tố hợp lệ mới được mã hóa thành nguồn ảnh.
  return qrSvg.startsWith("<svg") ? `data:image/svg+xml;charset=utf-8,${encodeURIComponent(qrSvg)}` : null;
}

export function AccountSecurity({ platformMfaRequired = false }: { platformMfaRequired?: boolean }) {
  const router = useRouter();
  const [status, setStatus] = useState<MfaStatus | null>(null);
  const [statusError, setStatusError] = useState<unknown>();
  const [isStatusLoading, setIsStatusLoading] = useState(true);
  const [view, setView] = useState<SecurityView>("overview");
  const [enrollment, setEnrollment] = useState<MfaEnrollment | null>(null);
  const [confirmCode, setConfirmCode] = useState("");
  const [confirmError, setConfirmError] = useState<string>();
  const [recoveryCodes, setRecoveryCodes] = useState<string[]>([]);
  const [hasSavedRecoveryCodes, setHasSavedRecoveryCodes] = useState(false);
  const [disablePassword, setDisablePassword] = useState("");
  const [disableCode, setDisableCode] = useState("");
  const [hasConfirmedDisable, setHasConfirmedDisable] = useState(false);
  const [disablePasswordError, setDisablePasswordError] = useState<string>();
  const [disableCodeError, setDisableCodeError] = useState<string>();
  const [operationError, setOperationError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<string>();

  const loadStatus = useCallback(async () => {
    setIsStatusLoading(true);
    setStatusError(undefined);
    try {
      setStatus(await getMfaStatus());
    } catch (reason) {
      setStatusError(reason);
    } finally {
      setIsStatusLoading(false);
    }
  }, []);

  useEffect(() => {
    let isMounted = true;
    getMfaStatus()
      .then((value) => {
        if (isMounted) setStatus(value);
      })
      .catch((reason: unknown) => {
        if (isMounted) setStatusError(reason);
      })
      .finally(() => {
        if (isMounted) setIsStatusLoading(false);
      });
    return () => {
      isMounted = false;
    };
  }, []);

  async function copyText(value: string, successMessage: string) {
    try {
      await navigator.clipboard.writeText(value);
      setFeedback(successMessage);
    } catch {
      setFeedback("Không thể sao chép tự động. Hãy chọn và sao chép thủ công.");
    }
  }

  async function startEnrollment() {
    setOperationError(undefined);
    setFeedback(undefined);
    setIsSubmitting(true);
    try {
      setEnrollment(await enrollMfa());
      setConfirmCode("");
      setConfirmError(undefined);
      setView("enroll");
    } catch (reason) {
      setOperationError(reason);
    } finally {
      setIsSubmitting(false);
    }
  }

  async function handleConfirm(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!/^\d{6}$/.test(confirmCode)) {
      setConfirmError("Nhập đủ mã xác thực gồm 6 chữ số.");
      return;
    }
    setConfirmError(undefined);
    setOperationError(undefined);
    setIsSubmitting(true);
    try {
      const result = await confirmMfa(confirmCode);
      setRecoveryCodes(result.recoveryCodes);
      setStatus({ enabled: true, recoveryCodesLeft: result.recoveryCodes.length });
      setConfirmCode("");
      setHasSavedRecoveryCodes(false);
      setView("recovery");
    } catch (reason) {
      if (reason instanceof ApiError && reason.code === "INVALID_MFA_CODE") {
        setConfirmError("Mã xác thực không đúng, đã dùng hoặc đã hết hạn. Hãy lấy mã mới và thử lại.");
      } else {
        setOperationError(reason);
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  function downloadRecoveryCodes() {
    const blob = new Blob([recoveryCodesText(recoveryCodes)], { type: "text/plain;charset=UTF-8" });
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement("a");
    anchor.href = url;
    anchor.download = "classos-ma-khoi-phuc.txt";
    anchor.click();
    URL.revokeObjectURL(url);
    setFeedback("Đã tạo tệp mã khôi phục trên thiết bị này.");
  }

  function closeRecoveryCodes() {
    if (!hasSavedRecoveryCodes) return;
    setRecoveryCodes([]);
    setEnrollment(null);
    setFeedback(undefined);
    setView("overview");
  }

  function openDisableForm() {
    setDisablePassword("");
    setDisableCode("");
    setHasConfirmedDisable(false);
    setDisablePasswordError(undefined);
    setDisableCodeError(undefined);
    setOperationError(undefined);
    setView("disable");
  }

  async function handleDisable(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!disablePassword || !disableCode.trim() || !hasConfirmedDisable) return;
    setDisablePasswordError(undefined);
    setDisableCodeError(undefined);
    setOperationError(undefined);
    setIsSubmitting(true);
    try {
      await disableMfa(disablePassword, disableCode.trim());
      setDisablePassword("");
      setDisableCode("");
      setStatus({ enabled: false, recoveryCodesLeft: 0 });
      setView("overview");
      setFeedback("Đã tắt xác thực hai lớp. Các phiên khác đã được thu hồi.");
    } catch (reason) {
      if (reason instanceof ApiError && reason.status === 400) {
        setDisablePasswordError("Mật khẩu hiện tại không đúng.");
      } else if (reason instanceof ApiError && reason.status === 401 && reason.code === "INVALID_MFA_CODE") {
        setDisableCodeError("Mã xác thực hoặc mã khôi phục không đúng.");
      } else {
        setOperationError(reason);
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  const qrUrl = enrollment ? qrSvgDataUrl(enrollment.qrSvg) : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Tài khoản</p>
          <h1 className="mt-2 text-3xl font-black tracking-tight">Bảo mật tài khoản</h1>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-slate-600">Bảo vệ tài khoản bằng mã dùng một lần từ ứng dụng xác thực.</p>
        </div>
        <Button type="button" variant="secondary" onClick={() => router.back()}>Quay lại cổng</Button>
      </div>

      {platformMfaRequired ? <Alert tone="danger"><p className="font-semibold">Tài khoản quản trị cần bật xác thực hai lớp để tiếp tục.</p></Alert> : null}
      {feedback ? <Alert tone="success"><p>{feedback}</p></Alert> : null}
      {operationError ? <ErrorNotice error={operationError} /> : null}

      <Card className="p-5 sm:p-6">
        {isStatusLoading ? <Spinner label="Đang tải trạng thái bảo mật" /> : null}
        {statusError ? <div className="space-y-4"><ErrorNotice error={statusError} /><Button type="button" variant="secondary" onClick={() => void loadStatus()}>Thử lại</Button></div> : null}

        {!isStatusLoading && !statusError && status && view === "overview" ? (
          <div className="space-y-5">
            <div>
              <h2 className="text-xl font-bold">Xác thực hai lớp</h2>
              <p className="mt-2 text-sm text-slate-600" aria-live="polite">
                Trạng thái: <strong className="text-slate-900">{status.enabled ? `Đã bật (còn ${status.recoveryCodesLeft} mã khôi phục)` : "Chưa bật"}</strong>
              </p>
            </div>
            {status.enabled ? (
              <Button type="button" variant="danger" onClick={openDisableForm}>Tắt xác thực hai lớp</Button>
            ) : (
              <Button type="button" onClick={() => void startEnrollment()} disabled={isSubmitting}>
                {isSubmitting ? "Đang chuẩn bị…" : "Bật xác thực hai lớp"}
              </Button>
            )}
          </div>
        ) : null}

        {view === "enroll" && enrollment ? (
          <div className="space-y-6">
            <div>
              <h2 className="text-xl font-bold">Thiết lập ứng dụng xác thực</h2>
              <p className="mt-2 text-sm leading-6 text-slate-600">Quét mã QR bằng Google Authenticator, Microsoft Authenticator, Authy hoặc ứng dụng tương thích.</p>
            </div>
            {qrUrl ? <Image src={qrUrl} alt="Mã QR thiết lập xác thực hai lớp" width={224} height={224} unoptimized className="mx-auto size-56 rounded-xl border border-slate-200 bg-white p-3" /> : <Alert tone="danger">Máy chủ không trả về mã QR SVG hợp lệ. Hãy hủy và thử lại.</Alert>}
            <div className="rounded-xl bg-slate-100 p-4">
              <p className="text-sm font-semibold text-slate-700">Không quét được? Nhập bí mật này bằng tay:</p>
              <code className="mt-2 block break-all font-mono text-lg font-bold tracking-wider text-slate-950">{formatMfaSecret(enrollment.secret)}</code>
              <Button type="button" variant="secondary" className="mt-3" onClick={() => void copyText(enrollment.secret, "Đã sao chép bí mật thiết lập.")}>Sao chép bí mật</Button>
            </div>
            <form onSubmit={handleConfirm} className="space-y-4" noValidate>
              <div>
                <label htmlFor="confirm-mfa-code" className="mb-2 block text-sm font-semibold text-slate-800">Mã xác thực 6 số</label>
                <Input
                  id="confirm-mfa-code"
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  autoFocus
                  maxLength={6}
                  value={confirmCode}
                  onChange={(event) => {
                    setConfirmCode(event.target.value.replace(/\D/g, "").slice(0, 6));
                    setConfirmError(undefined);
                  }}
                  aria-invalid={confirmError ? true : undefined}
                  aria-describedby={confirmError ? "confirm-mfa-error" : undefined}
                  disabled={isSubmitting}
                  required
                />
                {confirmError ? <p id="confirm-mfa-error" role="alert" className="mt-2 text-sm font-semibold text-red-700">{confirmError}</p> : null}
              </div>
              <div className="flex flex-wrap gap-3">
                <Button type="submit" disabled={isSubmitting || confirmCode.length !== 6}>{isSubmitting ? "Đang xác nhận…" : "Xác nhận và bật"}</Button>
                <Button type="button" variant="ghost" disabled={isSubmitting} onClick={() => { setEnrollment(null); setView("overview"); }}>Hủy</Button>
              </div>
            </form>
          </div>
        ) : null}

        {view === "recovery" ? (
          <div className="space-y-5">
            <Alert tone="danger"><p className="font-bold">Lưu ngay, sẽ không xem lại được</p><p className="mt-1">Mỗi mã khôi phục chỉ dùng một lần khi bạn không có ứng dụng xác thực.</p></Alert>
            <div className="grid grid-cols-1 gap-2 rounded-xl bg-slate-950 p-4 text-center text-white sm:grid-cols-2" aria-label="Danh sách mã khôi phục">
              {recoveryCodes.map((code) => <code key={code} className="rounded-lg bg-white/10 px-3 py-2 font-mono text-base">{code}</code>)}
            </div>
            <div className="flex flex-wrap gap-3">
              <Button type="button" variant="secondary" onClick={() => void copyText(recoveryCodes.join("\n"), "Đã sao chép tất cả mã khôi phục.")}>Sao chép tất cả</Button>
              <Button type="button" variant="secondary" onClick={downloadRecoveryCodes}>Tải tệp .txt</Button>
            </div>
            <label className="flex min-h-11 items-start gap-3 rounded-xl border border-slate-200 p-3 text-sm font-semibold">
              <input type="checkbox" className="mt-1 size-4" checked={hasSavedRecoveryCodes} onChange={(event) => setHasSavedRecoveryCodes(event.target.checked)} />
              Tôi đã lưu các mã này
            </label>
            <Button type="button" onClick={closeRecoveryCodes} disabled={!hasSavedRecoveryCodes}>Đóng</Button>
          </div>
        ) : null}

        {view === "disable" ? (
          <form onSubmit={handleDisable} className="space-y-5" noValidate>
            <div>
              <h2 className="text-xl font-bold">Tắt xác thực hai lớp</h2>
              <p className="mt-2 text-sm leading-6 text-slate-600">Nhập mật khẩu và mã xác thực hiện tại hoặc một mã khôi phục để xác nhận.</p>
            </div>
            <div>
              <label htmlFor="disable-password" className="mb-2 block text-sm font-semibold text-slate-800">Mật khẩu hiện tại</label>
              <Input id="disable-password" type="password" autoComplete="current-password" maxLength={1024} value={disablePassword} onChange={(event) => { setDisablePassword(event.target.value); setDisablePasswordError(undefined); }} aria-invalid={disablePasswordError ? true : undefined} aria-describedby={disablePasswordError ? "disable-password-error" : undefined} disabled={isSubmitting} required />
              {disablePasswordError ? <p id="disable-password-error" role="alert" className="mt-2 text-sm font-semibold text-red-700">{disablePasswordError}</p> : null}
            </div>
            <div>
              <label htmlFor="disable-code" className="mb-2 block text-sm font-semibold text-slate-800">Mã xác thực hoặc mã khôi phục</label>
              <Input id="disable-code" type="text" inputMode="numeric" autoComplete="one-time-code" maxLength={32} value={disableCode} onChange={(event) => { setDisableCode(event.target.value); setDisableCodeError(undefined); }} aria-invalid={disableCodeError ? true : undefined} aria-describedby={disableCodeError ? "disable-code-error" : undefined} disabled={isSubmitting} required />
              {disableCodeError ? <p id="disable-code-error" role="alert" className="mt-2 text-sm font-semibold text-red-700">{disableCodeError}</p> : null}
            </div>
            <label className="flex min-h-11 items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-3 text-sm font-semibold text-red-950">
              <input type="checkbox" className="mt-1 size-4" checked={hasConfirmedDisable} onChange={(event) => setHasConfirmedDisable(event.target.checked)} />
              Tôi xác nhận muốn tắt lớp bảo vệ bổ sung này
            </label>
            <div className="flex flex-wrap gap-3">
              <Button type="submit" variant="danger" disabled={isSubmitting || !disablePassword || !disableCode.trim() || !hasConfirmedDisable}>{isSubmitting ? "Đang tắt…" : "Xác nhận tắt"}</Button>
              <Button type="button" variant="ghost" disabled={isSubmitting} onClick={() => setView("overview")}>Hủy</Button>
            </div>
          </form>
        ) : null}
      </Card>

      <p className="text-xs leading-5 text-slate-500">Mật khẩu, mã xác thực, bí mật thiết lập và mã khôi phục chỉ được giữ trong bộ nhớ của trang này; ClassOS không lưu chúng vào localStorage hoặc sessionStorage.</p>
    </div>
  );
}
