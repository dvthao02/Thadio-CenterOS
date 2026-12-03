-- Chỉ dùng trong test: migration chạy thành công nhưng không seed chi nhánh mặc định, để kiểm tra VERIFICATION_FAILED.
CREATE TABLE branches (
    id         uuid        NOT NULL DEFAULT uuidv7() PRIMARY KEY,
    name       text        NOT NULL,
    is_default boolean     NOT NULL DEFAULT false
);
