export interface RoleMatrix {
  roles: { code: string; scope: "TENANT" | "PLATFORM"; dataScope: string; permissions: string[] }[];
  permissions: { code: string; scope: "TENANT" | "PLATFORM" }[];
}
