import { ChangePasswordForm } from "@/features/auth/change-password-form";

export default function ChangePasswordPage() {
  return (
    <div>
      <p className="text-sm font-semibold uppercase tracking-widest text-primary">Tài khoản</p>
      <h1 className="mt-2 text-2xl font-semibold tracking-tight">Đổi mật khẩu</h1>
      <p className="mt-2 text-sm leading-6 text-muted">Sau khi đổi thành công, các phiên đăng nhập khác sẽ bị thu hồi để bảo vệ tài khoản.</p>
      <ChangePasswordForm />
    </div>
  );
}
