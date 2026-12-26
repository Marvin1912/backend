-- A suggestion (pending, accepted or rejected) is meaningless once its suggested group is gone,
-- so it is removed together with the group instead of blocking the delete.
ALTER TABLE grocery.article_group_suggestion
    DROP CONSTRAINT article_group_suggestion_suggested_group_id_fkey,
    ADD CONSTRAINT article_group_suggestion_suggested_group_id_fkey
        FOREIGN KEY (suggested_group_id) REFERENCES grocery.article_group (id) ON DELETE CASCADE;
