import { ChangePasswordForm } from "@/features/auth/change-password-form";

export default function ChangePasswordPage() {
  return (
    <div>
      <p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Tài khoản</p>
      <h1 className="mt-2 text-2xl font-black tracking-tight">Đổi mật khẩu</h1>
      <p className="mt-2 text-sm leading-6 text-slate-600">Sau khi đổi thành công, các phiên đăng nhập khác sẽ bị thu hồi để bảo vệ tài khoản.</p>
      <ChangePasswordForm />
    </div>
  );
}
