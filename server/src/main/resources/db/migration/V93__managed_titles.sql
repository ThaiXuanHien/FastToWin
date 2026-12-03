-- Danh hiệu do admin tạo (issue #173). Danh hiệu có sẵn vẫn khai báo trong code; bảng này chỉ chứa danh hiệu mới.
-- Người chơi sở hữu danh hiệu qua player_cosmetics (cosmetic_type = 'TITLE').
CREATE TABLE managed_titles (
    id VARCHAR(32) PRIMARY KEY CHECK (id ~ '^title_[a-z0-9]+(_[a-z0-9]+)*$'),
    name_vi VARCHAR(24) NOT NULL CHECK (length(trim(name_vi)) > 0),
    name_en VARCHAR(24) NOT NULL CHECK (length(trim(name_en)) > 0),
    version INTEGER NOT NULL CHECK (version > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
