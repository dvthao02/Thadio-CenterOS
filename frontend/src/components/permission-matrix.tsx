"use client";

import { Fragment, type ReactNode } from "react";

/** Quyền tích được; `requires` là quyền được tích kèm (do backend quy định). */
export interface PermissionItem {
  code: string;
  requires: string[];
}

export type PermissionGroups = { title: string; items: [code: string, label: string][] }[];

export interface PermissionColumn {
  key: string;
  label: string;
  hint?: string;
  /** Cột chỉ để xem (Toàn quyền, Chủ trung tâm). */
  isLocked?: boolean;
  selected: ReadonlySet<string>;
  /** Quyền tích được ở cột này; thiếu nghĩa là mọi quyền. */
  allowed?: ReadonlySet<string>;
  actions?: ReactNode;
}

/**
 * Tích một quyền thì tích kèm các quyền nó cần; bỏ một quyền thì bỏ luôn các quyền cần nó.
 * Chỉ để người dùng thấy trước kết quả: backend tự bổ sung và từ chối lại một lần nữa.
 */
export function togglePermission(selected: ReadonlySet<string>, code: string, isChecked: boolean, items: PermissionItem[]): Set<string> {
  const next = new Set(selected);
  const pending = [code];
  while (pending.length) {
    const current = pending.pop()!;
    if (isChecked) {
      if (next.has(current)) continue;
      next.add(current);
      pending.push(...(items.find((item) => item.code === current)?.requires ?? []));
    } else {
      next.delete(current);
      pending.push(...items.filter((item) => item.requires.includes(current) && next.has(item.code)).map((item) => item.code));
    }
  }
  return next;
}

/** Ô tích cả nhóm của một vai: tích một nửa thì hiện dấu gạch. */
function GroupCheckbox({ column, title, codes, base, disabled, onToggle }: {
  column: PermissionColumn;
  title: string;
  codes: string[];
  base: string;
  disabled?: boolean;
  onToggle: (columnKey: string, code: string, isChecked: boolean) => void;
}) {
  const own = column.isLocked ? codes : codes.filter((code) => code !== base && (column.allowed?.has(code) ?? true));
  if (!own.length) return null;
  const count = own.filter((code) => column.selected.has(code)).length;
  return (
    <input
      type="checkbox"
      className="h-5 w-5"
      aria-label={`${column.label}: cả nhóm ${title}`}
      ref={(element) => { if (element) element.indeterminate = count > 0 && count < own.length; }}
      checked={count === own.length}
      disabled={disabled || column.isLocked}
      onChange={(event) => own.forEach((code) => onToggle(column.key, code, event.target.checked))}
    />
  );
}

/** Bảng quyền: mỗi dòng một quyền, mỗi cột một vai. `base` là quyền vai nào cũng có. */
export function PermissionMatrix({ caption, groups, columns, base, onToggle, disabled }: {
  caption: string;
  groups: PermissionGroups;
  columns: PermissionColumn[];
  base: string;
  onToggle: (columnKey: string, code: string, isChecked: boolean) => void;
  disabled?: boolean;
}) {
  return (
    <div className="ui-table-wrap">
      <table className="ui-table ui-table--matrix">
        <caption className="sr-only">{caption}</caption>
        <thead>
          <tr>
            <th scope="col">Quyền</th>
            {columns.map((column) => (
              <th scope="col" key={column.key}>
                <span className="flex items-center gap-1">{column.label}{column.actions}</span>
                {column.hint ? <span className="block font-normal">{column.hint}</span> : null}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {groups.map((group) => (
            <Fragment key={group.title}>
              <tr className="ui-matrix-group">
                <th scope="row">{group.title}</th>
                {columns.map((column) => (
                  <td key={column.key}>
                    <GroupCheckbox column={column} title={group.title} codes={group.items.map(([code]) => code)} base={base} disabled={disabled} onToggle={onToggle} />
                  </td>
                ))}
              </tr>
              {group.items.map(([code, label]) => (
                <tr key={code}>
                  <th scope="row" className="font-normal">{label}</th>
                  {columns.map((column) => {
                    const isUnavailable = !column.isLocked && column.allowed !== undefined && !column.allowed.has(code) && code !== base;
                    return (
                      <td key={column.key}>
                        {isUnavailable ? <span className="text-muted" title="Vai này không nhận được quyền này">—</span> : (
                          <input
                            type="checkbox"
                            className="h-5 w-5"
                            aria-label={`${column.label}: ${label}`}
                            checked={column.selected.has(code)}
                            disabled={disabled || column.isLocked || code === base}
                            onChange={(event) => onToggle(column.key, code, event.target.checked)}
                          />
                        )}
                      </td>
                    );
                  })}
                </tr>
              ))}
            </Fragment>
          ))}
        </tbody>
      </table>
    </div>
  );
}
