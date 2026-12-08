# 05 — Product & Business Logic

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Phạm vi đối chiếu

PRODUCT.md và quyết định ở OPEN_QUESTIONS: **pilot đầu chỉ thu sau, theo buổi** (Q10); tính PRESENT, LATE, ABSENT_UNEXCUSED, không tính ABSENT_EXCUSED (Q2); VND số nguyên (Q6); một hóa đơn mỗi học viên mỗi kỳ (Q5); không prorate ở pilot (Q4). Vì vậy thu trước, prorate, học bù, link mời **không** bị tính là lỗi.

## Đã đúng (có test)

Tính theo buổi đã chốt; snapshot giá; một hóa đơn sống mỗi học viên/kỳ; số hóa đơn tuần tự; hóa đơn đã phát hành bất biến; thu một phần, phân bổ cũ nhất trước, chặn thu vượt, idempotency; buổi hủy không tính phí.

## Sai hoặc thiếu

AUD-002 (tính phí hai lần), AUD-003 (đã nghỉ vẫn tính), AUD-020 (lệch sau điều chỉnh), AUD-021 (trọn khóa/gói bị bỏ lỡ), AUD-017 (không thông báo), AUD-024 (vai kép).

Lưu ý: chính sách MONTHLY và COURSE/PACKAGE chọn được trên UI dù nằm ngoài phạm vi pilot. MONTHLY thu đủ tháng bất kể ngày vào/ra (đúng với Q4 nhưng người dùng không được báo).

## Quy tắc suy ra từ mã, CẦN PRODUCT OWNER XÁC NHẬN

1. Tái ghi danh cùng lớp được lùi ngày tới đâu?
2. Lưu trữ học viên/kết thúc lớp có tự đóng ghi danh không, ngày nào?
3. Chỉ phát hành hóa đơn sau khi kỳ kết thúc: giữ nguyên?
4. Không kiểm trùng lịch giáo viên giữa các lớp: có cần?
5. Người ghi phiếu thu cũng là người hủy được (cùng quyền payment.record): có cần tách?
6. Thu vượt bị từ chối, không có số dư/hoàn tiền: ổn cho pilot?
7. Ghi chú buổi học, lý do hủy, lý do điều chỉnh hiển thị cho phụ huynh: đúng chủ ý?
8. Giáo viên được tự chốt buổi, sửa sau chốt không giới hạn thời gian (Q18 còn mở).
