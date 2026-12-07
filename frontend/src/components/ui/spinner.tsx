export function Spinner({ label = "Đang tải" }: { label?: string }) {
  return (
    <span className="inline-flex items-center gap-2" role="status">
      <span className="size-5 animate-spin rounded-full border-2 border-current border-r-transparent" aria-hidden="true" />
      <span>{label}</span>
    </span>
  );
}
