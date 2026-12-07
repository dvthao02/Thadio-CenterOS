"use client";

import { useEffect, useState } from "react";

import { getSelectedTenantId } from "@/lib/selected-organization";
import { listMemberships } from "@/services/auth-service";
import type { Membership } from "@/types/auth";

export function useSelectedMembership() {
  const [membership, setMembership] = useState<Membership>();
  const [isLoading, setIsLoading] = useState(true);
  useEffect(() => {
    const timer = setTimeout(() => { const tenantId = getSelectedTenantId(); if (!tenantId) { setIsLoading(false); return; } listMemberships().then((items) => setMembership(items.find((item) => item.tenantId === tenantId))).finally(() => setIsLoading(false)); }, 0);
    return () => clearTimeout(timer);
  }, []);
  return { membership, isLoading };
}
