"use client";

import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { listTenants } from "@/services/tenant-service";

export type Center = { id: string; name: string };

/** Tìm rồi chọn một trung tâm chưa lưu trữ. */
export function CenterPicker({ onPick }: { onPick: (center: Center) => void }) {
  const [search, setSearch] = useState("");
  const [matches, setMatches] = useState<Center[]>();
  const [error, setError] = useState<unknown>();

  async function find(event: FormEvent) {
    event.preventDefault();
    setError(undefined);
    try {
      const found = await listTenants({ q: search.trim(), size: 20 });
      setMatches(found.items.filter((item) => item.status !== "ARCHIVED").map((item) => ({ id: item.id, name: item.name })));
    } catch (failure) {
      setError(failure);
    }
  }

  return (
    <Card className="p-4">
      <form onSubmit={find} className="flex flex-wrap items-end gap-3">
        <div className="min-w-60 flex-1">
          <label htmlFor="center-search" className="mb-1 block text-sm font-semibold">Tìm trung tâm</label>
          <Input id="center-search" value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Tên trung tâm hoặc đường dẫn" />
        </div>
        <IconButton type="submit" icon="search" label="Tìm" variant="secondary" size="md" />
      </form>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {matches?.length === 0 ? <Alert className="mt-3">Không tìm thấy trung tâm.</Alert> : null}
      {matches?.length ? (
        <ul className="mt-3 flex flex-col gap-2">
          {matches.map((item) => <li key={item.id}><Button variant="secondary" size="sm" onClick={() => onPick(item)}>{item.name}</Button></li>)}
        </ul>
      ) : null}
    </Card>
  );
}
