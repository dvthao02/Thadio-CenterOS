import type { Metadata } from "next";

import { Brand } from "@/components/brand";
import { LogoutButton } from "@/components/logout-button";
import { PortalGuard } from "@/components/portal-guard";
import { AccountSecurity } from "@/features/auth/account-security";
import { ChangePasswordForm } from "@/features/auth/change-password-form";

export const metadata: Metadata = { title: "Bảo mật tài khoản" };

export default async function AccountSecurityPage({
  searchParams,
}: {
  searchParams: Promise<{ reason?: string | string[] }>;
}) {
  const reason = (await searchParams).reason;

  return (
    <PortalGuard>
      <header className="ui-mobile__header">
        <div className="mx-auto flex w-full max-w-4xl items-center justify-between">
          <Brand inverse />
          <LogoutButton />
        </div>
      </header>
      <main className="mx-auto max-w-4xl p-4 sm:p-6">
        <AccountSecurity platformMfaRequired={reason === "platform-mfa"} />
        <section className="mt-6 max-w-md" aria-labelledby="change-password-title">
          <h2 id="change-password-title">Đổi mật khẩu</h2>
          <ChangePasswordForm />
        </section>
      </main>
    </PortalGuard>
  );
}
