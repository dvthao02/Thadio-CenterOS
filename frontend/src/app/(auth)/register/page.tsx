import type { Metadata } from "next";

import { RegisterForm } from "@/features/auth/register-form";

export const metadata: Metadata = { title: "Đăng ký dùng thử" };

export default function RegisterPage() {
  return (
    <>
      <h1 className="text-2xl">Đăng ký dùng thử</h1>
      <p className="mt-2 text-muted">Để lại thông tin, ClassOS sẽ liên hệ và mở trung tâm cho bạn.</p>
      <div className="mt-8">
        <RegisterForm />
      </div>
    </>
  );
}
