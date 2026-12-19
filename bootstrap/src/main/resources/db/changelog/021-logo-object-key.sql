--liquibase formatted sql

--changeset goalissimo:021-logo-object-key
ALTER TABLE teams ADD COLUMN logo_object_key varchar(255);
--rollback ALTER TABLE teams DROP COLUMN logo_object_key;
