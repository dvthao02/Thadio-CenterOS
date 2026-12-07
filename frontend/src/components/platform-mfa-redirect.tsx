"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";

import { PLATFORM_MFA_REQUIRED_EVENT } from "@/lib/api-client";

export function PlatformMfaRedirect() {
  const router = useRouter();

  useEffect(() => {
    function handleMfaRequired() {
      router.replace("/account/security?reason=platform-mfa");
    }

    window.addEventListener(PLATFORM_MFA_REQUIRED_EVENT, handleMfaRequired);
    return () => window.removeEventListener(PLATFORM_MFA_REQUIRED_EVENT, handleMfaRequired);
  }, [router]);

  return null;
}
