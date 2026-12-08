import type { Metadata } from "next";

import { ActivateForm } from "@/features/auth/activate-form";

export const metadata: Metadata = { title: "Đặt mật khẩu" };

export default function ActivatePage() {
  return (
    <>
      <h1 className="text-2xl">Đặt mật khẩu</h1>
      <p className="mt-2 text-muted">Chọn mật khẩu mới cho tài khoản của bạn.</p>
      <div className="mt-8">
        <ActivateForm />
      </div>
    </>
  );
}
