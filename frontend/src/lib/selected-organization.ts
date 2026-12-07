const SELECTED_TENANT_KEY = "classos.selectedTenantId";

export function getSelectedTenantId(): string | null {
  if (typeof sessionStorage === "undefined") return null;
  return sessionStorage.getItem(SELECTED_TENANT_KEY);
}

export function selectOrganization(tenantId: string): void {
  sessionStorage.setItem(SELECTED_TENANT_KEY, tenantId);
  sessionStorage.removeItem("classos.selectedTenantSlug");
}

export function clearSelectedOrganization(): void {
  if (typeof sessionStorage === "undefined") return;
  sessionStorage.removeItem(SELECTED_TENANT_KEY);
  sessionStorage.removeItem("classos.selectedTenantSlug");
}
