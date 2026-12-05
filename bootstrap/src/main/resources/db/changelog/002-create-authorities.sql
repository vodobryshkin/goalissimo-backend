--liquibase formatted sql

--changeset goalissimo:002-create-authorities
CREATE TABLE authorities (
    user_id bigint NOT NULL REFERENCES users (user_id),
    authority_title varchar(255) NOT NULL,
    PRIMARY KEY (user_id, authority_title)
);
--rollback DROP TABLE authorities;
