import { Alert } from "@/components/ui/alert";

export function PermissionNote() {
  return (
    <Alert className="mt-5">
      Backend hiện chưa trả platform permission trong <code>/auth/me</code>. Các nút thay đổi dữ liệu được ẩn an toàn cho đến khi hợp đồng này được bổ sung; backend vẫn là nơi kiểm quyền thật.
    </Alert>
  );
}
