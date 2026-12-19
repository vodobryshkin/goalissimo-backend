--liquibase formatted sql

--changeset goalissimo:020-avatar-object-key
ALTER TABLE users ADD COLUMN avatar_object_key varchar(255);
--rollback ALTER TABLE users DROP COLUMN avatar_object_key;
