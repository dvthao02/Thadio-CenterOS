"use client";

import { useEffect, useState } from "react";

import { getMe } from "@/services/auth-service";
import type { UserProfile } from "@/types/auth";

export function useCurrentUser() {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    let isMounted = true;
    getMe()
      .then((value) => {
        if (isMounted) setUser(value);
      })
      .catch((reason: unknown) => {
        if (isMounted) setError(reason);
      })
      .finally(() => {
        if (isMounted) setIsLoading(false);
      });
    return () => {
      isMounted = false;
    };
  }, []);

  return { user, error, isLoading };
}
