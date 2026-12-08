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
      <header className="ui-mobile__header">
        <div className="mx-auto flex w-full max-w-4xl items-center justify-between">
          <Brand inverse />
          <LogoutButton />
        </div>
      </header>
      <main className="mx-auto max-w-4xl p-4 sm:p-6">
        <AccountSecurity platformMfaRequired={reason === "platform-mfa"} />
      </main>
    </PortalGuard>
  );
}
