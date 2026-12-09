import { IconButton } from "./button";

export function Pager({ page, size, total, unit, onPage }: { page: number; size: number; total: number; unit: string; onPage: (page: number) => void }) {
  return (
    <div className="mt-4 flex items-center justify-end gap-2">
      <span className="text-sm text-muted">Trang {page + 1} · {total} {unit}</span>
      <IconButton icon="left" label="Trang trước" variant="secondary" disabled={page === 0} onClick={() => onPage(page - 1)} />
      <IconButton icon="right" label="Trang sau" variant="secondary" disabled={(page + 1) * size >= total} onClick={() => onPage(page + 1)} />
    </div>
  );
}
