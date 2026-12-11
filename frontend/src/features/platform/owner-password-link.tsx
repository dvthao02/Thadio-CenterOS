"use client";

import { useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { issuePasswordLink } from "@/services/tenant-service";
import type { PasswordLink } from "@/types/tenant";

import { OneTimeLink } from "@/components/one-time-link";

/** Hỏi lại rồi cấp link; link hiện ngay trong lớp này và mất khi đóng. */
export function PasswordLinkDialog({ userId, name, onClose }: { userId: string; name: string; onClose: () => void }) {
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [link, setLink] = useState<PasswordLink>();
  const [error, setError] = useState<unknown>();

  async function issue() {
    setIsSubmitting(true);
    setError(undefined);
    try {
      setLink(await issuePasswordLink(userId));
    } catch (reason) {
      setError(reason);
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Dialog variant="center" title={`Link đặt mật khẩu cho ${name}`} onClose={onClose}>
      {link ? <OneTimeLink link={link} name={name} /> : (
        <>
          <Alert>Ai có link sẽ đặt được mật khẩu mới cho {name}. Hãy chắc chắn chính chủ đang yêu cầu. Link cũ (nếu có) sẽ hết dùng được.</Alert>
          <div className="mt-3 flex gap-2">
            <Button icon="done" disabled={isSubmitting} onClick={() => void issue()}>{isSubmitting ? "Đang tạo…" : "Xác nhận tạo link"}</Button>
            <Button variant="secondary" disabled={isSubmitting} onClick={onClose}>Hủy</Button>
          </div>
        </>
      )}
      {error ? <div className="mt-2"><ErrorNotice error={error} /></div> : null}
    </Dialog>
  );
}

export function OwnerPasswordLink({ userId, name, compact = false }: { userId: string; name: string; compact?: boolean }) {
  const [isOpen, setIsOpen] = useState(false);
  return (
    <>
      {compact
        ? <IconButton icon="key" label="Tạo link đặt mật khẩu" onClick={() => setIsOpen(true)} />
        : <div className="mt-2"><Button variant="secondary" size="sm" icon="key" onClick={() => setIsOpen(true)}>Tạo link đặt mật khẩu</Button></div>}
      {isOpen ? <PasswordLinkDialog userId={userId} name={name} onClose={() => setIsOpen(false)} /> : null}
    </>
  );
}
