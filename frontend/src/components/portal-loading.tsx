import { Spinner } from "./ui/spinner";

export function PortalLoading() {
  return (
    <div className="grid min-h-[50vh] place-items-center">
      <Spinner label="Đang tải dữ liệu" />
    </div>
  );
}
