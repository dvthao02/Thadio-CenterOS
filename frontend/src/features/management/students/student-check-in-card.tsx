"use client";

/* eslint-disable @next/next/no-img-element -- QR thẻ là SVG xác thực cùng origin và phải giữ nguyên để in. */

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { getStudentCheckInCode, rotateStudentCheckInCode, studentCheckInQrUrl } from "@/services/student-service";
import type { StudentCheckInCode } from "@/types/student";

export function StudentCheckInCard({ tenantId, studentId }: { tenantId: string; studentId: string }) {
  const [card, setCard] = useState<StudentCheckInCode>(); const [error, setError] = useState<unknown>(); const [message, setMessage] = useState(""); const [isLoading, setIsLoading] = useState(true);
  useEffect(() => { getStudentCheckInCode(tenantId, studentId).then(setCard).catch(setError).finally(() => setIsLoading(false)); }, [studentId, tenantId]);
  const [isRotating, setIsRotating] = useState(false);
  async function rotate() { setError(undefined); setCard(await rotateStudentCheckInCode(tenantId, studentId)); setMessage("Đã đổi mã. Hãy in lại thẻ mới."); setIsRotating(false); }
  return <section className="student-qr-section mt-8" aria-labelledby="student-qr-heading"><h2 id="student-qr-heading">Thẻ điểm danh QR</h2><p className="mt-1 text-sm text-muted">Thẻ chỉ dùng ghi điểm danh trong buổi học mà người quét có quyền.</p><Card className="student-qr-card mt-4 max-w-xl p-4 text-center">{isLoading ? <p>Đang tải mã thẻ…</p> : null}{card ? <><p className="student-qr-title text-xl font-semibold">ClassOS · Thẻ điểm danh</p><img className="mx-auto mt-4 aspect-square w-64 max-w-full" src={`${studentCheckInQrUrl(tenantId, studentId)}?code=${encodeURIComponent(card.code)}`} alt={`Mã QR điểm danh của ${card.studentName}`} /><p className="mt-3 text-lg font-semibold">{card.studentName}</p><p className="mt-1 break-all font-mono text-xs text-muted">{card.code}</p></> : null}{error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}{message ? <div className="mt-3"><Alert tone="success">{message}</Alert></div> : null}<div className="student-qr-actions mt-4 flex justify-center gap-2"><IconButton icon="print" label="In thẻ" variant="secondary" size="md" onClick={() => window.print()} /><IconButton icon="refresh" label="Đổi mã" variant="danger" size="md" onClick={() => setIsRotating(true)} /></div></Card>{isRotating ? <ConfirmDialog title="Đổi mã điểm danh" confirmLabel="Đổi mã" tone="danger" onCancel={() => setIsRotating(false)} onConfirm={rotate}>Đổi mã điểm danh? Mã cũ trên thẻ đã in sẽ vô hiệu ngay.</ConfirmDialog> : null}</section>;
}
