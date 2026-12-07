"use client";

/* eslint-disable @next/next/no-img-element -- QR thẻ là SVG xác thực cùng origin và phải giữ nguyên để in. */

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { getStudentCheckInCode, rotateStudentCheckInCode, studentCheckInQrUrl } from "@/services/student-service";
import type { StudentCheckInCode } from "@/types/student";

export function StudentCheckInCard({ tenantId, studentId }: { tenantId: string; studentId: string }) {
  const [card, setCard] = useState<StudentCheckInCode>(); const [error, setError] = useState<unknown>(); const [message, setMessage] = useState(""); const [isLoading, setIsLoading] = useState(true);
  useEffect(() => { getStudentCheckInCode(tenantId, studentId).then(setCard).catch(setError).finally(() => setIsLoading(false)); }, [studentId, tenantId]);
  async function rotate() { if (!window.confirm("Đổi mã điểm danh? Mã cũ trên thẻ đã in sẽ vô hiệu ngay.")) return; setError(undefined); try { setCard(await rotateStudentCheckInCode(tenantId, studentId)); setMessage("Đã đổi mã. Hãy in lại thẻ mới."); } catch (reason) { setError(reason); } }
  return <section className="student-qr-section mt-8" aria-labelledby="student-qr-heading"><h2 id="student-qr-heading" className="text-2xl font-black">Thẻ điểm danh QR</h2><p className="mt-1 text-sm text-slate-600">Thẻ chỉ dùng ghi điểm danh trong buổi học mà người quét có quyền.</p><Card className="student-qr-card mt-4 max-w-xl p-5 text-center">{isLoading ? <p>Đang tải mã thẻ…</p> : null}{card ? <><p className="student-qr-title text-xl font-black">ClassOS · Thẻ điểm danh</p><img className="mx-auto mt-4 aspect-square w-64 max-w-full" src={`${studentCheckInQrUrl(tenantId, studentId)}?code=${encodeURIComponent(card.code)}`} alt={`Mã QR điểm danh của ${card.studentName}`} /><p className="mt-3 text-lg font-bold">{card.studentName}</p><p className="mt-1 break-all font-mono text-xs text-slate-500">{card.code}</p></> : null}{error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}{message ? <div className="mt-3"><Alert tone="success">{message}</Alert></div> : null}<div className="student-qr-actions mt-4 flex justify-center gap-2"><Button variant="secondary" onClick={() => window.print()}>In thẻ</Button><Button variant="danger" onClick={() => void rotate()}>Đổi mã</Button></div></Card></section>;
}
