-- Company follow-up reminders for the placement cell.
ALTER TABLE college_companies
    ADD COLUMN next_follow_up DATE         NULL,
    ADD COLUMN follow_up_note VARCHAR(500) NULL;

-- Name and reply address on the college's e-mails (the sending address stays ProveYu's, so delivery is unaffected).
ALTER TABLE college_profiles
    ADD COLUMN mail_from_name VARCHAR(100) NULL,
    ADD COLUMN mail_reply_to  VARCHAR(190) NULL;
