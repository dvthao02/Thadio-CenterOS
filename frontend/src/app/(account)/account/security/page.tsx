import type { Metadata } from "next";

import { Brand } from "@/components/brand";
import { LogoutButton } from "@/components/logout-button";
import { PortalGuard } from "@/components/portal-guard";
import { AccountSecurity } from "@/features/auth/account-security";

export const metadata: Metadata = { title: "Bảo mật tài khoản" };

export default async function AccountSecurityPage({
  searchParams,
}: {
  searchParams: Promise<{ reason?: string | string[] }>;
}) {
  const reason = (await searchParams).reason;

  return (
    <PortalGuard>
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-4xl items-center justify-between px-4 py-4 sm:px-6">
          <Brand />
          <LogoutButton />
        </div>
      </header>
      <main className="mx-auto max-w-4xl p-4 sm:p-6 lg:py-10">
        <AccountSecurity platformMfaRequired={reason === "platform-mfa"} />
      </main>
    </PortalGuard>
  );
}
