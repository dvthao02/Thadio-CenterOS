import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";

export function ComingSoon({ title }: { title: string }) {
  return (
    <div>
      <PageHeader title={title} meta="Sắp có" />
      <Card className="p-4 text-muted">Chức năng này chưa thuộc TASK-013 và chưa có dữ liệu giả hay nghiệp vụ tự suy diễn.</Card>
    </div>
  );
}
