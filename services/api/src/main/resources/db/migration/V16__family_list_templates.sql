-- P1.16D 手动清单模板：家庭的可复用清单快照（标题、类型、条目文本）。
-- 模板与清单实例完全解耦：删除模板不影响由其创建的清单，
-- 反之亦然。模板完全手动维护，AI 不生成、不推荐。
CREATE TABLE family_list_templates (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id   BIGINT NOT NULL REFERENCES families(id),
    title       TEXT NOT NULL,
    list_type   TEXT NOT NULL,
    items       TEXT[] NOT NULL DEFAULT '{}',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_list_templates_title_present CHECK (length(btrim(title)) > 0),
    CONSTRAINT chk_list_templates_title_length CHECK (char_length(title) <= 120),
    CONSTRAINT chk_list_templates_type CHECK (
        list_type IN ('shopping', 'packing', 'medical', 'activity', 'other')
    ),
    CONSTRAINT chk_list_templates_items_count CHECK (array_length(items, 1) IS NULL OR array_length(items, 1) <= 100)
);

CREATE INDEX idx_list_templates_family ON family_list_templates(family_id);

-- 预置一个可删除的"出门 / 旅行"示例模板（每个家庭一份）。
INSERT INTO family_list_templates (family_id, title, list_type, items)
SELECT id, '出门 / 旅行', 'packing', ARRAY[
    '身份证件与票务',
    '充电器与充电线',
    '常用药品',
    '换洗衣物',
    '孩子的安抚物与尿不湿',
    '零食与水'
]
FROM families;
