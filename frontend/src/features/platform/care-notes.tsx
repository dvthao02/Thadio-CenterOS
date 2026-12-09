"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Badge } from "@/components/ui/badge";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { ActionLayer } from "@/components/ui/layers";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { formatDate, formatDateTime, toLocalDateInput } from "@/lib/utils";
import { addCareNote, completeFollowUp, listCareNotes } from "@/services/care-service";
import type { CareNote } from "@/types/care";

import { PLATFORM_SUPPORT_MANAGE } from "@/types/auth";

import { usePlatformPermission } from "./platform-access";
import { SUPPORT_PRIVACY_HINT } from "./support-list";

/** Ghi chú chăm sóc của một trung tâm; ghi kèm ngày hẹn thì đến ngày sẽ hiện trên Dashboard. */
export function CareNotes({ tenantId }: { tenantId: string }) {
  const notify = useToast();
  const canWrite = usePlatformPermission(PLATFORM_SUPPORT_MANAGE);
  const [notes, setNotes] = useState<CareNote[]>();
  const [body, setBody] = useState("");
  const [followUpOn, setFollowUpOn] = useState("");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  const load = useCallback(() => {
    listCareNotes(tenantId).then(setNotes).catch(setError);
  }, [tenantId]);

  useEffect(() => load(), [load]);

  async function submit(event: FormEvent, close: () => void) {
    event.preventDefault();
    if (!body.trim()) return;
    setError(undefined);
    setIsSubmitting(true);
    try {
      await addCareNote(tenantId, { body: body.trim(), followUpOn: followUpOn || undefined });
      setBody("");
      setFollowUpOn("");
      notify("Đã lưu ghi chú.");
      close();
      load();
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  async function complete(id: string) {
    setError(undefined);
    try {
      await completeFollowUp(id);
      notify("Đã đánh dấu làm xong.");
      load();
    } catch (failure) {
      setError(failure);
    }
  }

  return (
    <Card className="p-4">
      <div className="flex items-center justify-between gap-3">
        <h2>Chăm sóc</h2>
        {canWrite ? <ActionLayer label="Thêm ghi chú" icon="plus">{(close) => <form onSubmit={(event) => void submit(event, close)} aria-label="Thêm ghi chú chăm sóc">
        <label htmlFor="care-body" className="mb-1 block text-sm font-semibold">Ghi chú</label>
        <textarea id="care-body" required maxLength={2000} className="w-full" value={body} onChange={(event) => setBody(event.target.value)} disabled={isSubmitting} />
        <p className="mt-1 text-xs text-muted">{SUPPORT_PRIVACY_HINT}</p>
        <div className="mt-2 flex flex-wrap items-end gap-3">
          <div>
            <label htmlFor="care-follow-up" className="mb-1 block text-sm font-semibold">Hẹn gọi lại (không bắt buộc)</label>
            <Input id="care-follow-up" type="date" min={toLocalDateInput(new Date())} value={followUpOn} onChange={(event) => setFollowUpOn(event.target.value)} disabled={isSubmitting} />
          </div>
          <Button type="submit" icon="save" disabled={isSubmitting || !body.trim()}>{isSubmitting ? "Đang lưu…" : "Lưu ghi chú"}</Button>
        </div>
        {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      </form>}</ActionLayer> : null}
      </div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {!notes && !error ? <Spinner label="Đang tải ghi chú" /> : null}
      {notes?.length === 0 ? <p className="mt-3 text-sm text-muted">Chưa có ghi chú nào.</p> : null}
      <ul className="mt-3 space-y-3">
        {notes?.map((note) => (
          <li key={note.id} className="border-t border-line pt-3">
            <p className="whitespace-pre-wrap">{note.body}</p>
            <p className="mt-1 text-xs text-muted">{note.createdByName ?? "—"} · {formatDateTime(note.createdAt)}</p>
            {note.followUpOn ? (
              <div className="mt-1 flex flex-wrap items-center gap-2">
                <Badge tone={note.doneAt ? "success" : "warning"}>{note.doneAt ? "Đã làm" : "Hẹn"} {formatDate(note.followUpOn)}</Badge>
                {note.doneAt || !canWrite ? null : <IconButton icon="done" label="Đánh dấu đã làm" onClick={() => void complete(note.id)} />}
              </div>
            ) : null}
          </li>
        ))}
      </ul>
    </Card>
  );
}
