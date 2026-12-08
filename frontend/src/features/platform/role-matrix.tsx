"use client";

import { Fragment, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { getRoleMatrix } from "@/services/role-service";
import { PLATFORM_TENANT_READ } from "@/types/auth";
import type { RoleMatrix as Matrix } from "@/types/role";

import { usePlatformPermission } from "./platform-access";
import { DATA_SCOPE_LABELS, PERMISSION_GROUPS, PLATFORM_PERMISSION_LABELS, TENANT_ROLE_COLUMNS } from "./role-presenter";

export function RoleMatrix() {
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const [matrix, setMatrix] = useState<Matrix>();
  const [error, setError] = useState<unknown>();

  useEffect(() => {
    if (!canView) return;
    getRoleMatrix().then(setMatrix).catch(setError);
  }, [canView]);

  if (!canView) return <Alert>Tài khoản không có quyền xem phân quyền.</Alert>;

  const roleOf = (code: string) => matrix?.roles.find((role) => role.code === code);
  const tenantCodes = matrix?.permissions.filter((item) => item.scope === "TENANT").map((item) => item.code) ?? [];
  const labelled = new Set(PERMISSION_GROUPS.flatMap((group) => group.items.map(([code]) => code)));
  const others = tenantCodes.filter((code) => !labelled.has(code));
  const groups = [
    ...PERMISSION_GROUPS.map((group) => ({ title: group.title, items: group.items.filter(([code]) => tenantCodes.includes(code)) })),
    { title: "Khác", items: others.map((code): [string, string] => [code, code]) },
  ].filter((group) => group.items.length > 0);
  const platformRoles = matrix?.roles.filter((role) => role.scope === "PLATFORM") ?? [];

  return (
    <div>
      <PageHeader title="Phân quyền" />
      <Alert className="mb-3">
        Chỉ xem. Quyền của các vai này giống nhau ở mọi trung tâm và chỉ thay đổi theo bản phần mềm. Gán vai cho nhân viên do chủ trung tâm làm trong cổng quản lý.
      </Alert>
      {error ? <ErrorNotice error={error} /> : null}
      {!matrix && !error ? <Spinner label="Đang tải phân quyền" /> : null}

      {matrix ? (
        <>
          <div className="ui-table-wrap">
            <table className="ui-table">
              <thead>
                <tr>
                  <th scope="col">Quyền</th>
                  {TENANT_ROLE_COLUMNS.map((role) => (
                    <th scope="col" key={role.code}>
                      <span className="block">{role.label}</span>
                      <span className="block font-normal text-muted">{DATA_SCOPE_LABELS[roleOf(role.code)?.dataScope ?? ""] ?? ""}</span>
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {groups.map((group) => (
                  <Fragment key={group.title}>
                    <tr><th scope="colgroup" colSpan={TENANT_ROLE_COLUMNS.length + 1}>{group.title}</th></tr>
                    {group.items.map(([code, label]) => (
                      <tr key={code}>
                        <th scope="row" className="font-normal">{label}</th>
                        {TENANT_ROLE_COLUMNS.map((role) => (
                          <td key={role.code}>
                            {roleOf(role.code)?.permissions.includes(code)
                              ? <><span aria-hidden="true">✓</span><span className="sr-only">Có</span></>
                              : <span className="sr-only">Không</span>}
                          </td>
                        ))}
                      </tr>
                    ))}
                  </Fragment>
                ))}
              </tbody>
            </table>
          </div>

          {platformRoles.map((role) => (
            <Card className="mt-5 p-4" key={role.code}>
              <h2>{role.code === "PLATFORM_ADMIN" ? "Quản trị ClassOS" : role.code}</h2>
              <ul className="mt-2 list-disc pl-5">
                {role.permissions.map((code) => <li key={code}>{PLATFORM_PERMISSION_LABELS[code] ?? code}</li>)}
              </ul>
              <p className="mt-2 text-sm text-muted">Không xem được hồ sơ học viên, điểm danh hay học phí của trung tâm. Cấp vai này bằng lệnh trên máy chủ.</p>
            </Card>
          ))}
        </>
      ) : null}
    </div>
  );
}
