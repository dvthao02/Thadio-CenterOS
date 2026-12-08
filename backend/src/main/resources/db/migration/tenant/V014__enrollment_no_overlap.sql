-- AUD-002 (BR-003): cùng học viên và lớp, khoảng hiệu lực của các ghi danh không được giao nhau, nếu không hóa đơn tính hai lần.
-- Chạy bằng role classos_migration, search_path = schema tenant.
-- Chỉ kiểm khi THÊM ghi danh: kết thúc ghi danh chỉ thu hẹp khoảng nên không tạo thêm giao nhau, và dữ liệu cũ (nếu đã lỡ chồng) vẫn sửa được.
-- Hai ghi danh ACTIVE cùng lúc đã do uq_enrollments_active_student_class chặn (kể cả khi hai yêu cầu đồng thời).

CREATE FUNCTION enrollments_no_overlap() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM enrollments e
            WHERE e.student_id = NEW.student_id AND e.class_id = NEW.class_id
                AND NOT (e.status = 'ACTIVE' AND NEW.status = 'ACTIVE')
                AND (e.effective_to IS NULL OR e.effective_to >= NEW.effective_from)
                AND (NEW.effective_to IS NULL OR NEW.effective_to >= e.effective_from)) THEN
        RAISE EXCEPTION 'Ghi danh trùng khoảng thời gian với ghi danh khác của cùng học viên và lớp' USING ERRCODE = 'exclusion_violation';
    END IF;
    RETURN NEW;
END
$$;
CREATE TRIGGER trg_enrollments_no_overlap
    BEFORE INSERT ON enrollments
    FOR EACH ROW EXECUTE FUNCTION enrollments_no_overlap();
