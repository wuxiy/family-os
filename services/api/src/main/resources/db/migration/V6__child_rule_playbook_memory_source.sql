ALTER TABLE memory_candidates
    DROP CONSTRAINT chk_memory_candidates_source_type;

ALTER TABLE memory_candidates
    ADD CONSTRAINT chk_memory_candidates_source_type
        CHECK (source_type IN ('ai_summary', 'child_rule_review', 'child_rule_playbook'));
